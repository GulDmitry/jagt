package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.FlowReports.Landed;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.ClosedTable;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** The tick's door: what a task's stored facts land it on, whatever it missed. */
@RequiredArgsConstructor
public final class Reconciliations {

  private static final String REVIEWED_LINE = "reviewed — checks green, no unresolved comments";

  private static final String APPROVED_LINE = "approved — checks green, request approved";

  private static final String FAILED_LINE = "checks failed on the pushed head";

  private static final Map<TaskStatus, Function<TaskState, @Nullable String>> LINES =
      ClosedTable.over(
          TaskStatus.class,
          Map.ofEntries(
              Map.entry(TaskStatus.APPROVED, _ -> APPROVED_LINE),
              Map.entry(TaskStatus.CI_FAILED, _ -> FAILED_LINE),
              Map.entry(TaskStatus.DEPLOY_CONFLICT, Reconciliations::standing),
              Map.entry(TaskStatus.DEPLOYED, Reconciliations::standing),
              Map.entry(TaskStatus.NEW, Reconciliations::reviewed),
              Map.entry(TaskStatus.PLAN_PENDING, Reconciliations::reviewed),
              Map.entry(TaskStatus.IN_PROGRESS, Reconciliations::reviewed),
              Map.entry(TaskStatus.VERIFYING, Reconciliations::reviewed),
              Map.entry(TaskStatus.REVIEW_PENDING, Reconciliations::reviewed),
              Map.entry(TaskStatus.SHIPPING, Reconciliations::reviewed),
              Map.entry(TaskStatus.CI_POLLING, Reconciliations::reviewed),
              Map.entry(TaskStatus.REVIEWED, Reconciliations::reviewed),
              Map.entry(TaskStatus.REVERTED, Reconciliations::reviewed),
              Map.entry(TaskStatus.DONE, Reconciliations::reviewed)));

  private final ReducingStore tasks;
  private final Clock clock;

  /**
   * The task where its stored facts land it, whatever read or report it missed; a session signing
   * nothing is given its turn's budget to start it. Where {@code unshipped} says its worktree holds
   * work beyond the pushed head, no request-derived status lands. A task landing nothing is decided
   * over its steps in flight, the host read's clock held while jagt's own reach is lost; the
   * landing stays the tick's alone.
   */
  public Reconciled reconcile(
      String taskId, Budgets budgets, Arbiter.Profile profile, BooleanSupplier unshipped) {
    AtomicReference<Reconciled> reconciled =
        new AtomicReference<>(
            new Reconciled(Optional.empty(), new Decision.Stay(), Optional.empty()));
    tasks.reduce(
        taskId,
        (reducer, task) -> reconciledOn(reducer, task, budgets, profile, unshipped, reconciled));
    return reconciled.get();
  }

  private TaskState reconciledOn(
      TaskReducer reducer,
      TaskState task,
      Budgets budgets,
      Arbiter.Profile profile,
      BooleanSupplier unshipped,
      AtomicReference<Reconciled> reconciled) {
    long now = clock.millis();
    TaskState ticked =
        reducer
            .standing()
            .ticked(task, budgets.sessionTurn().toMillis(), unshipped, to -> line(to, task), now);
    if (!ticked.equals(task)) {
      reconciled.set(new Reconciled(landed(task, ticked), new Decision.Stay(), Optional.empty()));
      return ticked;
    }
    TaskState counted = budgets.reachLost() ? HostReadBeat.held(task, now) : task;
    StandingMoves.Reading reading = reducer.standing().decided(counted, profile, budgets, now);
    Decision decision = reading.decision();
    Decision taken =
        decision instanceof Decision.Land land && land.move() instanceof TaskMove.Ticked
            ? new Decision.Stay()
            : decision;
    reconciled.set(new Reconciled(Optional.empty(), taken, reading.stuck()));
    return reducer.standing().attempted(counted, taken, now);
  }

  private static @Nullable String line(TaskStatus to, TaskState task) {
    return ClosedTable.row(LINES, to).apply(task);
  }

  private static String reviewed(TaskState task) {
    return REVIEWED_LINE;
  }

  private static @Nullable String standing(TaskState task) {
    return task.standing().message();
  }

  private static Optional<Landed> landed(TaskState task, TaskState ticked) {
    TaskStatus previous = task.standing().status();
    TaskStatus now = ticked.standing().status();
    return previous == now ? Optional.empty() : Optional.of(new Landed(previous, now));
  }

  /**
   * The status the task's stored facts landed it on, or, where they land nothing, what its steps in
   * flight call for, a retry's or a restart's attempt already written; {@code stuck} says where a
   * task staying stands where no clock, session or stop accounts for it.
   */
  public record Reconciled(Optional<Landed> landed, Decision decision, Optional<Stuck> stuck) {}
}
