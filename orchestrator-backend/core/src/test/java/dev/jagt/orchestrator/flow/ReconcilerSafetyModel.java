package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.REPORT;
import static dev.jagt.orchestrator.flow.RegionIds.STOP;

import dev.jagt.orchestrator.flow.ReconcilerFaultTableModel.Fault;
import dev.jagt.orchestrator.flow.ReconcilerFaultTableModel.Response;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

final class ReconcilerSafetyModel {

  private static final Set<TaskStatus> REQUEST_DERIVED =
      EnumSet.of(TaskStatus.REVIEWED, TaskStatus.APPROVED);

  private final Reconciler reconciler;
  private final ReconcilerFlightModel flight;
  private final ReconcilerStepsModel steps;

  ReconcilerSafetyModel(
      Reconciler reconciler, ReconcilerFlightModel flight, ReconcilerStepsModel steps) {
    this.reconciler = reconciler;
    this.flight = flight;
    this.steps = steps;
  }

  void safety(ReconcilerRunModel run, ReconcilerWorldModel at, Decision decision, String after) {
    Holder holder = reconciler.holder(flight.stored(at, 0));
    if (holder == Holder.Fixed.HUMAN && relays(decision)) {
      run.violation(at, "S2 jagt moved where the human holds the turn: " + decision, after);
    }
    StopKind stop = at.chart().get(STOP);
    if (stop != StopKind.NONE && !(decision instanceof Decision.Stay) && !named(stop, decision)) {
      run.violation(at, "S5 a stopped task took more than its read: " + decision, after);
    }
    if (decision instanceof Decision.Land land && land.move() instanceof TaskMove.Ticked ticked) {
      heldByWork(run, at, ticked, after);
    }
  }

  private void heldByWork(
      ReconcilerRunModel run, ReconcilerWorldModel at, TaskMove.Ticked ticked, String after) {
    boolean reportOpen = StatusSets.standsThroughRead(at.chart().get(REPORT));
    replaced(run, at, ticked, reportOpen, after);
    replaced(run, at, TickLandings.withUnshipped(ticked), true, after);
  }

  private void replaced(
      ReconcilerRunModel run,
      ReconcilerWorldModel at,
      TaskMove.Ticked tick,
      boolean holds,
      String after) {
    TaskStatus landed = steps.stepped(run, at, tick, ActionOrigin.JAGT).status();
    if (holds && landed != at.status() && REQUEST_DERIVED.contains(landed)) {
      run.violation(at, "S7 a read replaced unfinished work with " + landed + ": " + tick, after);
    }
  }

  void restarted(
      ReconcilerRunModel run,
      ReconcilerWorldModel at,
      ReconcilerWorldModel next,
      Decision decision,
      long now) {
    if (decision instanceof Decision.Stay || decision instanceof Decision.Land) {
      return;
    }
    Decision again = reconciler.decide(flight.stored(next, now), now);
    if (again.equals(decision)) {
      run.violation(at, "S4 a restart repeats " + decision, "restart");
    }
  }

  static void tabled(ReconcilerRunModel run, Decision decision) {
    Optional<Response> response =
        switch (decision) {
          case Decision.Retry retry -> Optional.of(Response.RETRY);
          case Decision.Restart restart -> Optional.of(Response.RESTART);
          case Decision.Stop stop -> Optional.of(Response.STOP);
          case null, default -> Optional.empty();
        };
    ProgressStep step = stepOf(decision);
    Set<Response> admitted = EnumSet.noneOf(Response.class);
    Arrays.stream(Fault.values())
        .filter(Fault::missedBeat)
        .forEach(fault -> admitted.addAll(ReconcilerFaultTableModel.admits(fault, step)));
    response
        .filter(taken -> !admitted.contains(taken))
        .ifPresent(taken ->
            run.offTable()
                .add(step.getClass().getSimpleName() + " " + taken + " on a missed beat"));
  }

  private static boolean relays(Decision decision) {
    return switch (decision) {
      case Decision.Retry retry -> holdsTheTurn(retry.step());
      case Decision.Restart restart -> holdsTheTurn(restart.step());
      case null, default -> false;
    };
  }

  private static boolean holdsTheTurn(ProgressStep step) {
    return step instanceof ProgressStep.SessionTurn || step instanceof ProgressStep.JudgeRound;
  }

  private static ProgressStep stepOf(Decision decision) {
    return switch (decision) {
      case null -> throw new IllegalArgumentException("decision");
      case Decision.Land land -> land.step();
      case Decision.Rerun rerun -> rerun.step();
      case Decision.Repeat repeat -> repeat.step();
      case Decision.Retry retry -> retry.step();
      case Decision.Restart restart -> restart.step();
      case Decision.Stop halt -> halt.step();
      case Decision.Stay stay -> new ProgressStep.SessionTurn();
    };
  }

  private static boolean named(StopKind stop, Decision decision) {
    ProgressStep step = stepOf(decision);
    return (stop == StopKind.HOST_READ && step instanceof ProgressStep.HostRead)
        || (stop == StopKind.DEPLOY_READ && step instanceof ProgressStep.Deploy);
  }
}
