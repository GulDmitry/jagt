package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * The second door into the machine: a status the task itself reports, rather than one an action led
 * to. Every report comes through here, so the machine has no entrance without a rule on it — a task
 * cannot talk itself onto a shared branch, out of one, or closed.
 */
@RequiredArgsConstructor
public class FlowReports {

  private final ReducingStore tasks;
  private final Checkers checkers;
  private final ReportRules rules;
  private final ReportWrites writes;

  public TaskStatus verified(boolean passed) {
    return rules.verified(passed);
  }

  public boolean reportable(TaskStatus from, TaskStatus to) {
    return rules.reportable(from, to);
  }

  public boolean report(String taskId, TaskStatus status, @Nullable String message) {
    return report(taskId, status, AgentReport.PLAIN, message);
  }

  public boolean report(
      String taskId, TaskStatus status, AgentReport means, @Nullable String message) {
    return report(taskId, status, means, message, (_, next) -> next).isPresent();
  }

  /**
   * The same, plus whatever else the report established. Applied in the SAME write, because a
   * status that refuses to exist without its link must not be able to land first; {@code
   * alsoRecord} is handed the status BEFORE it.
   */
  public Optional<Landed> report(
      String taskId,
      TaskStatus status,
      AgentReport means,
      @Nullable String message,
      BiFunction<TaskStatus, TaskState, TaskState> alsoRecord) {
    return report(taskId, status, means, message, alsoRecord, _ -> false);
  }

  /**
   * The same, told per task whether a hand-back still owes jagt a verification run. Asked of the
   * state being written, so two reports arriving together cannot disagree about it.
   */
  public Optional<Landed> report(
      String taskId,
      TaskStatus status,
      AgentReport means,
      @Nullable String message,
      BiFunction<TaskStatus, TaskState, TaskState> alsoRecord,
      Predicate<TaskState> verificationOwed) {
    return report(taskId, status, means, message, alsoRecord, verificationOwed, _ -> true);
  }

  Optional<Landed> report(
      String taskId,
      TaskStatus status,
      AgentReport means,
      @Nullable String message,
      BiFunction<TaskStatus, TaskState, TaskState> alsoRecord,
      Predicate<TaskState> verificationOwed,
      Predicate<TaskState> standing) {
    // Judged against the state being WRITTEN, not one read a moment earlier: two reports arriving
    // together
    // must not both pass on a status neither of them ends up leaving from.
    AtomicReference<Landed> landed = new AtomicReference<>();
    AtomicReference<String> refused = new AtomicReference<>();
    tasks.reduce(
        taskId,
        (reducer, task) -> {
          Optional<TaskState> stopped = stoppedBefore(task, standing, status, means, refused);
          if (stopped.isPresent()) {
            return stopped.get();
          }
          TaskState said =
              writes.reportedState(reducer, task, status, means, message, verificationOwed);
          landed.set(new Landed(task.standing().status(), said.standing().status()));
          return alsoRecord.apply(task.standing().status(), said);
        });
    Optional<String> why =
        Optional.ofNullable(refused.get())
            .or(() ->
                ReportLandings.reportable(status)
                    ? Optional.empty()
                    : rules.refusedReport(status, status));
    if (why.isPresent()) {
      throw Refusal.byState(why.get());
    }
    return Optional.ofNullable(landed.get());
  }

  private Optional<TaskState> stoppedBefore(
      TaskState task,
      Predicate<TaskState> standing,
      TaskStatus status,
      AgentReport means,
      AtomicReference<String> refused) {
    if (!standing.test(task)) {
      return Optional.of(task);
    }
    Optional<String> why =
        rules
            .refusedReport(task.standing().status(), status, means, task.gate().planGate())
            .or(() -> deployUndecided(task, status))
            .or(() ->
                ReportLandings.refusedAtShip(
                    task.work().turnOrNone(), task.placement().hasReviewRequest(), status, means));
    if (why.isPresent()) {
      refused.set(why.get());
      return Optional.of(task.withGate(g -> g.refused(RefusalKind.STATUS_REPORT)));
    }
    return Optional.empty();
  }

  /**
   * Why a task live on the deploy branch may not leave it yet: its deploy is undecided until the
   * pipeline on each landed tip reads green and no checker is reading it. A red one comes back as
   * the deploy conflict.
   */
  private Optional<String> deployUndecided(TaskState task, TaskStatus to) {
    Deployment deployment = task.work().deployment();
    if (!StageStatuses.checkedWhereItLanded(task.standing().status())
        || to == task.standing().status()
        || deployment == null) {
      return Optional.empty();
    }
    if (deployment.undecided()) {
      return Optional.of(
          "the deploy is undecided: its pipeline has not read green yet; a red one hands you the"
              + " deploy worktree with the failing job. End your turn.");
    }
    return checkers.of(task).containsValue(CheckerPhase.READING)
        ? Optional.of(
            "the deploy is undecided: a checker is still reading it; a row it finds not met comes"
                + " back to you as a round. End your turn.")
        : Optional.empty();
  }

  /** Refuses a no_plan report where jagt holds the gate; the task is written nothing else. */
  public void requireNoPlanAllowed(String taskId) {
    AtomicReference<String> refused = new AtomicReference<>();
    tasks.reduce(
        taskId,
        (reducer, task) -> {
          Optional<String> why = reducer.gates().refusedNoPlan(task);
          why.ifPresent(refused::set);
          return why.isPresent() ? task.withGate(g -> g.refused(RefusalKind.STATUS_REPORT)) : task;
        });
    if (refused.get() != null) {
      throw Refusal.byState(refused.get());
    }
  }

  /** The status a report found the task in, and the one it left it in. */
  public record Landed(TaskStatus previous, TaskStatus now) {}
}
