package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.PLAN;
import static dev.jagt.orchestrator.flow.RegionIds.STOP;
import static dev.jagt.orchestrator.flow.RegionIds.TURN;

import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.flow.session.TurnKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.statechart.StatechartBuilder;
import dev.jagt.statechart.TransitionBuilder;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

/** The regions of what a task has been through: stop, plan and turn. */
final class ProgressRegions {

  private static final Set<TaskStatus> ROUND_PAST_PLAN =
      EnumSet.of(
          TaskStatus.SHIPPING,
          TaskStatus.REVIEW_PENDING,
          TaskStatus.CI_POLLING,
          TaskStatus.CI_FAILED,
          TaskStatus.REVIEWED,
          TaskStatus.APPROVED,
          TaskStatus.DEPLOYED,
          TaskStatus.DEPLOY_CONFLICT,
          TaskStatus.REVERTED);

  private final Composition composition;
  private final Predicate<TaskStatus> planMayComeFirst;

  ProgressRegions(Composition composition, Predicate<TaskStatus> planMayComeFirst) {
    this.composition = composition;
    this.planMayComeFirst = planMayComeFirst;
  }

  void stops(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(STOP, StopKind.NONE);
    chart
        .transitions()
        .onMatching(
            STOP, StopKind.NONE, TaskMove.Lifted.class, "lift", new TaskMove.Lifted()::equals)
        .emit(new TaskEffect.Lifts())
        .to(StopKind.NONE);
    for (TaskStop.Trigger.Ends ends : TaskStop.Trigger.Ends.values()) {
      stopsEnding(chart, ends);
    }
    for (StopKind left : EnumSet.of(StopKind.LIFT, StopKind.SESSION_REPORT)) {
      leftUnowned(chart, left);
    }
  }

  private static void leftUnowned(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, StopKind left) {
    chart
        .transitions()
        .onMatching(
            STOP,
            left,
            TaskMove.StopRetyped.class,
            "a loop left unlifted is no one's",
            move ->
                move instanceof TaskMove.StopRetyped retyped
                    && retyped.stop().trigger().endsOn(TaskStop.Trigger.Ends.OWNED))
        .emitFor(move -> new TaskEffect.Stops(((TaskMove.StopRetyped) move).stop()))
        .to(StopKind.OWNED);
  }

  private static void stopsEnding(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, TaskStop.Trigger.Ends ends) {
    StopKind kind = StopKind.of(ends);
    chart
        .transitions()
        .onMatching(
            STOP,
            StopKind.NONE,
            TaskMove.StopSet.class,
            "stop ending on " + ends,
            move -> move instanceof TaskMove.StopSet set && set.stop().trigger().endsOn(ends))
        .emitFor(ProgressRegions::stopOf)
        .to(kind);
    chart
        .transitions()
        .onMatching(STOP, kind, TaskMove.Lifted.class, "lift", new TaskMove.Lifted()::equals)
        .emit(new TaskEffect.Lifts())
        .to(StopKind.NONE);
    if (ends == TaskStop.Trigger.Ends.LIFT || ends == TaskStop.Trigger.Ends.OWNED) {
      chart
          .transitions()
          .onMatching(
              STOP, kind, TaskMove.Escalated.class, "escalate", new TaskMove.Escalated()::equals)
          .emit(new TaskEffect.Escalates())
          .to(StopKind.NONE);
    }
    if (ends == TaskStop.Trigger.Ends.PAUSE) {
      return;
    }
    chart
        .transitions()
        .onMatching(
            STOP,
            kind,
            TaskMove.StopEnded.class,
            ends + " ends it",
            new TaskMove.StopEnded(ends)::equals)
        .emit(new TaskEffect.ClearsStop())
        .to(StopKind.NONE);
    chart
        .transitions()
        .onMatching(
            STOP,
            kind,
            TaskMove.RequestReplaced.class,
            "a new request voids it",
            new TaskMove.RequestReplaced()::equals)
        .emit(new TaskEffect.ClearsStop())
        .to(StopKind.NONE);
  }

  private static TaskEffect stopOf(TaskMove move) {
    return new TaskEffect.Stops(((TaskMove.StopSet) move).stop());
  }

  void plans(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(PLAN, PlanGate.OPEN);
    chart
        .transitions()
        .onMatching(
            PLAN,
            PlanGate.OPEN,
            TaskMove.Autoplanned.class,
            "autoplan",
            new TaskMove.Autoplanned()::equals)
        .emit(new TaskEffect.GatesPlan(PlanGate.CLOSED))
        .to(PlanGate.CLOSED);
    TaskEffect requiresPlan = new TaskEffect.GatesPlan(PlanGate.REQUIRED);
    for (PlanGate from : EnumSet.of(PlanGate.OPEN, PlanGate.CLOSED)) {
      chart
          .transitions()
          .onMatching(
              PLAN,
              from,
              TaskMove.PlanAsked.class,
              "plan mode",
              move -> move instanceof TaskMove.PlanAsked asked && asked.planMode())
          .when((active, _) -> planMayComeFirst.test(active.state(LIFECYCLE)))
          .emit(requiresPlan)
          .to(PlanGate.REQUIRED);
    }
    chart
        .transitions()
        .onMatching(
            PLAN,
            PlanGate.CLOSED,
            TaskMove.NoPlanDeclared.class,
            "no plan declared",
            move -> move instanceof TaskMove.NoPlanDeclared declared && !declared.outside())
        .emit(new TaskEffect.GatesPlan(PlanGate.OPEN))
        .to(PlanGate.OPEN);
    Predicate<TaskMove> planApproved = new TaskMove.PlanApproved()::equals;
    TaskEffect opensPlan = new TaskEffect.GatesPlan(PlanGate.OPEN);
    for (PlanGate from : EnumSet.of(PlanGate.CLOSED, PlanGate.REQUIRED)) {
      chart
          .transitions()
          .onMatching(
              PLAN,
              from,
              TaskMove.ApprovalAsked.class,
              "approval asked",
              move ->
                  move instanceof TaskMove.ApprovalAsked asked
                      && (asked.human() || !asked.outside() || asked.sound()))
          .internal();
      chart
          .transitions()
          .onMatching(PLAN, from, TaskMove.PlanApproved.class, "plan approved", planApproved)
          .emit(opensPlan)
          .to(PlanGate.OPEN);
    }
    chart
        .transitions()
        .onMatching(
            PLAN,
            PlanGate.CLOSED,
            TaskMove.Relayed.class,
            "round past the plan",
            TaskMove.Relayed.class::isInstance)
        .when((active, _) -> ROUND_PAST_PLAN.contains(active.state(LIFECYCLE)))
        .emit(new TaskEffect.GatesPlan(PlanGate.OPEN))
        .to(PlanGate.OPEN);
  }

  void turns(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(TURN, TurnKind.CLOSED);
    Predicate<TaskMove> turnClosed = new TaskMove.TurnClosed()::equals;
    TaskEffect closesTurn = new TaskEffect.ClosesTurn();
    for (TurnKind from : TurnKind.values()) {
      relayed(chart, from);
      TransitionBuilder<TaskMove, ChartFacts, TaskEffect, TurnKind> closed =
          chart
              .transitions()
              .onMatching(TURN, from, TaskMove.TurnClosed.class, "turn closed", turnClosed)
              .emit(closesTurn);
      if (from == TurnKind.CLOSED) {
        closed.internal();
      } else {
        closed.to(TurnKind.CLOSED);
      }
      composition.roles().forEach(role -> role.declareTurnEdge(chart, from));
      for (TurnKind restored : TurnKind.values()) {
        chart
            .transitions()
            .onMatching(
                TURN,
                from,
                TaskMove.TurnRestored.class,
                "turn restored " + restored,
                move ->
                    move instanceof TaskMove.TurnRestored undone
                        && TurnKind.of(undone.before()) == restored)
            .emitFor(ProgressRegions::restoresTurn)
            .to(restored);
      }
    }
  }

  private static TaskEffect restoresTurn(TaskMove move) {
    return new TaskEffect.RestoresTurn(((TaskMove.TurnRestored) move).before());
  }

  private void relayed(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, TurnKind from) {
    TransitionBuilder<TaskMove, ChartFacts, TaskEffect, TurnKind> relayed =
        chart
            .transitions()
            .onMatching(
                TURN, from, TaskMove.Relayed.class, "relayed", TaskMove.Relayed.class::isInstance)
            .emitFor(move ->
                new TaskEffect.OpensTurn(
                    ((TaskMove.Relayed) move).step(),
                    ((TaskMove.Relayed) move).digest(),
                    ((TaskMove.Relayed) move).answered()));
    if (from == TurnKind.OPEN) {
      relayed.internal();
    } else {
      relayed.to(TurnKind.OPEN);
    }
  }
}
