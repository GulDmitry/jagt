package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * The second door into the machine: a status the task itself reports, rather than one an action led
 * to. Every report comes through here, so the machine has no entrance without a rule on it — a task
 * cannot talk itself onto a shared branch, out of one, or closed.
 */
@RequiredArgsConstructor
public class FlowReports {

  private static final String REVIEWED_LINE = "reviewed — checks green, no unresolved comments";

  private static final String APPROVED_LINE = "approved — checks green, request approved";

  private static final String FAILED_LINE = "checks failed on the pushed head";

  private final ReducingStore tasks;
  private final Clock clock;
  private final Checkers checkers;
  private final FlowRules rules;

  /**
   * Whether a report of an open request, none of whose links the repository's remote owns, ships
   * nothing.
   */
  public static boolean missedShip(TaskStatus said, boolean everyLinkForeign) {
    return everyLinkForeign && said == TaskStatus.CI_POLLING;
  }

  /** The status such a report lands on: a missed ship leaves the task where it stands. */
  public static TaskStatus landing(TaskStatus said, TaskStatus standing, boolean everyLinkForeign) {
    return missedShip(said, everyLinkForeign) ? standing : said;
  }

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

  private Optional<Landed> report(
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
          TaskState said = reportedState(reducer, task, status, means, message, verificationOwed);
          landed.set(new Landed(task.standing().status(), said.standing().status()));
          return alsoRecord.apply(task.standing().status(), said);
        });
    Optional<String> why =
        Optional.ofNullable(refused.get())
            .or(() ->
                FlowRules.reportable(status)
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
                FlowRules.refusedAtShip(
                    task.work().turnOrNone(), task.hasReviewRequest(), status, means));
    if (why.isPresent()) {
      refused.set(why.get());
      return Optional.of(task.refused(RefusalKind.STATUS_REPORT));
    }
    return Optional.empty();
  }

  private TaskState reportedState(
      TaskReducer reducer,
      TaskState task,
      TaskStatus status,
      AgentReport means,
      @Nullable String message,
      Predicate<TaskState> verificationOwed) {
    TaskMove.Reported move =
        new TaskMove.Reported(status, !means.asks() && verificationOwed.test(task));
    TaskState said =
        reducer.reduce(
            reducer.said(task, means), move, lineOf(task, means, message), false, clock.millis());
    return declined(reducer, said, means, status);
  }

  /**
   * Why a task live on the deploy branch may not leave it yet: its deploy is undecided until the
   * pipeline on each landed tip reads green and no checker is reading it. A red one comes back as
   * the deploy conflict.
   */
  private Optional<String> deployUndecided(TaskState task, TaskStatus to) {
    Deployment deployment = task.work().deployment();
    if (!FlowRules.checkedWhereItLanded(task.standing().status())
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
          Optional<String> why = reducer.refusedNoPlan(task);
          why.ifPresent(refused::set);
          return why.isPresent() ? task.refused(RefusalKind.STATUS_REPORT) : task;
        });
    if (refused.get() != null) {
      throw Refusal.byState(refused.get());
    }
  }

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
          return reducer.asked(task, kind, message, clock.millis());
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
        report(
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
          return reducer.turnClosed(task.restoredFrom(read, now), now);
        });
    return undone.get();
  }

  private static boolean standing(TaskState task, TaskState read) {
    return SessionStanding.of(task).equals(SessionStanding.of(read));
  }

  private TaskState declined(
      TaskReducer reducer, TaskState said, AgentReport means, TaskStatus status) {
    TaskState declined = said;
    for (Map.Entry<String, CheckerPhase> checker : checkers.of(said).entrySet()) {
      if (checker.getValue() == CheckerPhase.ROUND_OPEN) {
        declined =
            reducer.checkerDeclined(declined, checker.getKey(), means, status, clock.millis());
      }
    }
    return declined;
  }

  /**
   * A question still reaches the card; once one is behind, the line falls back to the status's own.
   */
  private static @Nullable String lineOf(
      TaskState task, AgentReport means, @Nullable String message) {
    if (!FlowRules.holdsItsLine(task.standing().status()) || means.asks()) {
      return message;
    }
    return task.standing().report().asks() ? null : task.standing().message();
  }

  /**
   * The task where its stored facts land it, whatever read or report it missed; a session signing
   * nothing is given its turn's budget to start it. Where {@code unshipped} says its worktree holds
   * work beyond the pushed head, no request-derived status lands. A task landing nothing is decided
   * over its steps in flight, the host read's clock held while jagt's own reach is lost; the
   * landing stays the tick's alone.
   */
  public Reconciled reconcile(
      String taskId,
      Reconciler.Budgets budgets,
      Arbiter.Profile profile,
      BooleanSupplier unshipped) {
    AtomicReference<Reconciled> reconciled =
        new AtomicReference<>(new Reconciled(Optional.empty(), new Reconciler.Decision.Stay()));
    tasks.reduce(
        taskId,
        (reducer, task) -> reconciledOn(reducer, task, budgets, profile, unshipped, reconciled));
    return reconciled.get();
  }

  private TaskState reconciledOn(
      TaskReducer reducer,
      TaskState task,
      Reconciler.Budgets budgets,
      Arbiter.Profile profile,
      BooleanSupplier unshipped,
      AtomicReference<Reconciled> reconciled) {
    long now = clock.millis();
    TaskState ticked =
        reducer.ticked(
            task,
            budgets.sessionTurn().toMillis(),
            unshipped,
            to ->
                switch (to) {
                  case APPROVED -> APPROVED_LINE;
                  case CI_FAILED -> FAILED_LINE;
                  case DEPLOY_CONFLICT, DEPLOYED -> task.standing().message();
                  default -> REVIEWED_LINE;
                },
            now);
    if (!ticked.equals(task)) {
      reconciled.set(new Reconciled(landed(task, ticked), new Reconciler.Decision.Stay()));
      return ticked;
    }
    TaskState counted = budgets.reachLost() ? reducer.held(task, now) : task;
    Reconciler.Decision decision = reducer.decided(counted, profile, budgets, now);
    Reconciler.Decision taken =
        decision instanceof Reconciler.Decision.Land ? new Reconciler.Decision.Stay() : decision;
    reconciled.set(new Reconciled(Optional.empty(), taken));
    return reducer.attempted(counted, taken, now);
  }

  private static Optional<Landed> landed(TaskState task, TaskState ticked) {
    TaskStatus previous = task.standing().status();
    TaskStatus now = ticked.standing().status();
    return previous == now ? Optional.empty() : Optional.of(new Landed(previous, now));
  }

  /**
   * The line a task live on the deploy branch carries while jagt reads the pipeline on its deploy
   * commit; any other task is left alone.
   */
  public void deployLine(String taskId, Generation readAt, String message) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer.observed(
                task,
                readAt,
                current ->
                    !FlowRules.checkedWhereItLanded(current.standing().status())
                            || message.equals(current.standing().message())
                        ? current
                        : reducer.stayed(current, message, false, clock.millis())));
  }

  /**
   * A pipeline red on the code on {@code project}'s deploy commit, recorded as the conflict the
   * deploy is held by, with its line, for the tick to hand back. A task not live on the deploy
   * branch, or whose deploy already stands in conflict, is left alone.
   */
  public void deployRed(String taskId, Generation readAt, String project, String message) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer.observed(task, readAt, current -> redOn(reducer, current, project, message)));
  }

  private TaskState redOn(TaskReducer reducer, TaskState current, String project, String message) {
    Deployment deployment = current.work().deployment();
    if (!FlowRules.checkedWhereItLanded(current.standing().status())
        || deployment == null
        || deployment.conflictedTarget().isPresent()) {
      return current;
    }
    return reducer.stayed(
        reducer.deployStepped(
            current,
            new DeployStep.Conflicted(project, Deployment.Cause.RED_PIPELINE),
            clock.millis()),
        message,
        false,
        clock.millis());
  }

  /**
   * A later green pipeline on each held repository's deploy branch, containing its deploy commit,
   * recorded as ending the red pipelines the deploy is held by, with its line, for the tick to
   * land. A deploy held by anything else is left alone.
   */
  public void deployRedDisproved(String taskId, Generation readAt, String message) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer.observed(task, readAt, current -> redDisprovedOn(reducer, current, message)));
  }

  private TaskState redDisprovedOn(TaskReducer reducer, TaskState current, String message) {
    Deployment deployment = current.work().deployment();
    if (deployment == null || !deployment.heldByRedPipeline()) {
      return current;
    }
    return reducer.stayed(
        reducer.deployStepped(current, new DeployStep.RedDisproved(), clock.millis()),
        message,
        false,
        clock.millis());
  }

  /**
   * Marks {@code bare} as the landed targets that settled with no pipeline listed; a target listed
   * since is cleared.
   */
  public void deployBare(String taskId, Generation readAt, List<String> bare) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer.observed(
                task,
                readAt,
                current ->
                    reducer.deployStepped(current, new DeployStep.Bare(bare), clock.millis())));
  }

  /**
   * Counts a read that could not list {@code unread}'s pipeline, null where it listed every one;
   * the reads running, at most.
   */
  public int deployReadOn(String taskId, Generation readAt, @Nullable String unread) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer.observed(
                task,
                readAt,
                current ->
                    reducer.deployStepped(current, new DeployStep.ReadOn(unread), clock.millis())));
    return tasks
        .task(taskId)
        .map(taskState -> taskState.work().deployment())
        .map(deployment ->
            deployment.targets().stream().mapToInt(Deployment.Target::unreadReads).max().orElse(0))
        .orElse(0);
  }

  /**
   * The pipeline of {@code project}'s tip re-run, recorded before it is sent so a restart never
   * sends it again.
   */
  public void deployRetried(String taskId, String project, String tip) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer.deployStepped(task, new DeployStep.Retried(project, tip), clock.millis()));
  }

  public void deployGreen(String taskId, Generation readAt) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer.observed(
                task,
                readAt,
                current -> reducer.deployStepped(current, new DeployStep.Green(), clock.millis())));
  }

  public void deployAsked(String taskId, String digest) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer.deployStepped(task, new DeployStep.Asked(digest), clock.millis()));
  }

  /** The status a report found the task in, and the one it left it in. */
  public record Landed(TaskStatus previous, TaskStatus now) {}

  /**
   * What a report made while standing found: it landed, the task moved on, or the task is not held.
   */
  public enum Claimed {
    LANDED,
    MOVED_ON,
    GONE
  }

  /**
   * The status the task's stored facts landed it on, or, where they land nothing, what its steps in
   * flight call for, a retry's or a restart's attempt already written.
   */
  public record Reconciled(Optional<Landed> landed, Reconciler.Decision decision) {}
}
