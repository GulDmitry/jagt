package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.FlowReports.Landed;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Standing;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * The writes judged against the status and turn a reader saw, and the questions jagt itself asks.
 */
@RequiredArgsConstructor
public final class StandingClaims {

  private final ReducingStore tasks;
  private final Clock clock;
  private final FlowReports reports;

  /**
   * A question jagt itself puts about a task, which keeps its status: a status no session reports
   * cannot carry it.
   */
  public boolean ask(String taskId, AgentReport kind, String message) {
    AtomicBoolean found = new AtomicBoolean();
    tasks.reduce(
        taskId,
        (reducer, task) -> {
          found.set(true);
          return Reduction.stayed(reducer.turns().said(task, kind), message, false, clock.millis());
        });
    return found.get();
  }

  /**
   * A report that lands only while the task still has the status and turn {@code read} had, judged
   * in the write itself, so nothing lands between the check and the status.
   */
  public Claimed reportWhileStanding(
      String taskId,
      TaskState read,
      TaskStatus status,
      AgentReport means,
      @Nullable String message,
      UnaryOperator<TaskState> alsoRecord) {
    AtomicReference<Boolean> moved = new AtomicReference<>(false);
    Predicate<TaskState> standing =
        task -> {
          boolean stands = standing(task, read);
          moved.set(!stands);
          return stands;
        };
    Optional<Landed> landed =
        reports.report(
            taskId,
            status,
            means,
            message,
            (_, next) -> JudgeRoundBeat.stamped(alsoRecord.apply(next), read, clock),
            _ -> false,
            standing);
    return landed.isPresent() ? Claimed.LANDED : moved.get() ? Claimed.MOVED_ON : Claimed.GONE;
  }

  /** The same claim for a write that moves no status. */
  public Claimed claimWhileStanding(String taskId, TaskState read, UnaryOperator<TaskState> write) {
    AtomicReference<Claimed> claimed = new AtomicReference<>(Claimed.GONE);
    tasks.reduce(
        taskId,
        (_, task) -> {
          boolean stands = standing(task, read);
          claimed.set(stands ? Claimed.LANDED : Claimed.MOVED_ON);
          return stands ? JudgeRoundBeat.stamped(write.apply(task), read, clock) : task;
        });
    return claimed.get();
  }

  /**
   * Puts the task back as {@code read} had it and hands its turn to the human, while the turn is
   * still the one the claim opened; false where the task moved on since, which is left as it is.
   */
  public boolean undoClaim(String taskId, TaskState read, Turn claimed) {
    AtomicBoolean undone = new AtomicBoolean();
    tasks.reduce(taskId, (reducer, task) -> undone(reducer, task, read, claimed, undone));
    return undone.get();
  }

  private TaskState undone(
      TaskReducer reducer, TaskState task, TaskState read, Turn claimed, AtomicBoolean undone) {
    if (!task.work().turnOrNone().sameTurnAs(claimed)) {
      return task;
    }
    undone.set(true);
    long now = clock.millis();
    TurnMoves turns = reducer.turns();
    return turns
        .turnClosed(turns.claimRestored(task, Standing.PendingClaim.Saved.of(read), now), now)
        .withStanding(s -> s.withoutBeat(JudgeRoundBeat.STEP));
  }

  /**
   * Undoes the open claim and writes it once more, its turn opened afresh with the attempts spent
   * kept; false where no claim stands unanswered.
   */
  public boolean retryClaim(String taskId) {
    AtomicBoolean retried = new AtomicBoolean();
    tasks.reduce(taskId, (reducer, task) -> retried(reducer, task, retried));
    return retried.get();
  }

  private TaskState retried(TaskReducer reducer, TaskState task, AtomicBoolean retried) {
    Standing.PendingClaim open = task.standing().claim();
    if (open == null || !task.work().turnOrNone().sameTurnAs(open.turn())) {
      return task;
    }
    retried.set(true);
    long now = clock.millis();
    TurnMoves turns = reducer.turns();
    TaskState undone = turns.turnClosed(turns.claimRestored(task, open.before(), now), now);
    TaskState restored = turns.claimRestored(undone, open.after(), now);
    TaskState relayed =
        turns.relayed(
            restored, open.turn().step(), open.turn().digest(), open.turn().answered(), now);
    Standing.PendingClaim again =
        new Standing.PendingClaim(open.before(), open.after(), relayed.work().turnOrNone());
    TaskState claimed = relayed.withStanding(s -> s.withClaim(again));
    return JudgeRoundBeat.reclaimed(claimed, task.standing().beats().get(JudgeRoundBeat.STEP), now);
  }

  /** Undoes the open claim, if any, and leaves the judge round to the human. */
  public boolean leaveClaim(String taskId) {
    tasks.reduce(taskId, this::left);
    return true;
  }

  private TaskState left(TaskReducer reducer, TaskState task) {
    long now = clock.millis();
    Standing.PendingClaim open = task.standing().claim();
    TaskState base =
        open != null && task.work().turnOrNone().sameTurnAs(open.turn())
            ? reducer
                .turns()
                .turnClosed(reducer.turns().claimRestored(task, open.before(), now), now)
            : task;
    TaskState cleared = base.withStanding(s -> s.withClaim(null).withoutBeat(JudgeRoundBeat.STEP));
    return reducer.standIn().arbiterLeft(cleared, "judge round");
  }

  private static boolean standing(TaskState task, TaskState read) {
    return SessionStanding.of(task).equals(SessionStanding.of(read));
  }

  /**
   * What a report made while standing found: it landed, the task moved on, or the task is not held.
   */
  public enum Claimed {
    LANDED,
    MOVED_ON,
    GONE
  }
}
