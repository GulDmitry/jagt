package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.FlowReports.Landed;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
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
          return reducer.turns().asked(task, kind, message, clock.millis());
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
            (_, next) -> alsoRecord.apply(next),
            _ -> false,
            standing);
    return landed.isPresent() ? Claimed.LANDED : moved.get() ? Claimed.MOVED_ON : Claimed.GONE;
  }

  /** The same claim for a write that moves no status. */
  public Claimed claimWhileStanding(String taskId, TaskState read, UnaryOperator<TaskState> write) {
    AtomicReference<Claimed> claimed = new AtomicReference<>(Claimed.GONE);
    tasks.updateTask(
        taskId,
        task -> {
          boolean stands = standing(task, read);
          claimed.set(stands ? Claimed.LANDED : Claimed.MOVED_ON);
          return stands ? write.apply(task) : task;
        });
    return claimed.get();
  }

  /**
   * Puts the task back as {@code read} had it and hands its turn to the human, while the turn is
   * still the one the claim opened; false where the task moved on since, which is left as it is.
   */
  public boolean undoClaim(String taskId, TaskState read, Turn claimed) {
    AtomicBoolean undone = new AtomicBoolean();
    tasks.reduce(
        taskId,
        (reducer, task) -> {
          if (!task.work().turnOrNone().sameTurnAs(claimed)) {
            return task;
          }
          undone.set(true);
          long now = clock.millis();
          return reducer.turns().turnClosed(task.restoredFrom(read, now), now);
        });
    return undone.get();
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
