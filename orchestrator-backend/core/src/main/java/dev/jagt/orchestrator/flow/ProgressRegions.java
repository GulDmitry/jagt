package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.ALWAYS;
import static dev.jagt.orchestrator.flow.ChartRegions.ASK;
import static dev.jagt.orchestrator.flow.ChartRegions.LIFECYCLE;
import static dev.jagt.orchestrator.flow.ChartRegions.PLAN;
import static dev.jagt.orchestrator.flow.ChartRegions.REPORT;
import static dev.jagt.orchestrator.flow.ChartRegions.SESSION;
import static dev.jagt.orchestrator.flow.ChartRegions.STOP;
import static dev.jagt.orchestrator.flow.ChartRegions.TURN;
import static dev.jagt.orchestrator.flow.StatusSets.HELD;

import dev.jagt.orchestrator.flow.session.AskStamp;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.flow.session.TurnKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.statechart.Guard;
import dev.jagt.statechart.StatechartBuilder;
import dev.jagt.statechart.TransitionBuilder;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

/** The regions of what a task has been through: stop, plan, report, turn and session. */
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
            move -> move instanceof TaskMove.StopSet set && set.stop().trigger().ends() == ends)
        .emitFor(ProgressRegions::stopOf)
        .to(kind);
    chart
        .transitions()
        .onMatching(STOP, kind, TaskMove.Lifted.class, "lift", new TaskMove.Lifted()::equals)
        .emit(new TaskEffect.Lifts())
        .to(StopKind.NONE);
    if (ends == TaskStop.Trigger.Ends.LIFT) {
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

  void says(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(REPORT, AgentReport.PLAIN);
    for (AgentReport from : AgentReport.values()) {
      said(
          chart,
          from,
          "said on a status that holds its line",
          from.asks() ? AgentReport.PLAIN : from,
          TaskMove.Said.class,
          move -> move instanceof TaskMove.Said said && !said.means().asks(),
          (active, _) -> HELD.contains(active.state(LIFECYCLE)));
      becomes(chart, from);
      if (from != AgentReport.PLAIN) {
        clears(chart, from);
      }
    }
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

  private static TaskEffect signs(TaskMove move) {
    return new TaskEffect.Signs(((TaskMove.Signed) move).sign());
  }

  void sessions(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(SESSION, SessionPhase.NONE);
    chart.states().datum(ASK, facts -> facts.stampedAsk() ? AskStamp.STAMPED : AskStamp.NONE);
    composition.roles().forEach(role -> role.declareBeneath(chart));
    Set<SessionPhase> turnsEnd =
        EnumSet.of(SessionPhase.NONE, SessionPhase.WORKING, SessionPhase.IDLE, SessionPhase.QUIET);
    TaskMove unstamps = new TaskMove.Stamped(AgentReport.PLAIN);
    TaskMove stamps = new TaskMove.Stamped(AgentReport.PERMISSION);
    for (SessionPhase from : SessionPhase.values()) {
      startedOver(chart, from);
      chart
          .transitions()
          .onMatching(
              SESSION,
              from,
              TaskMove.Signed.class,
              "work started clearing a stamped permission",
              move ->
                  move instanceof TaskMove.Signed signed
                      && signed.sign() instanceof SessionSign.WorkStarted)
          .when((active, _) ->
              active.state(REPORT) == AgentReport.PERMISSION
                  && active.datum(ASK) == AskStamp.STAMPED)
          .emitFor(ProgressRegions::signs)
          .raise(unstamps)
          .to(SessionPhase.WORKING);
      signed(chart, from, "work started", SessionPhase.WORKING, SessionSign.WorkStarted.class);
      chart
          .transitions()
          .onMatching(
              SESSION,
              from,
              TaskMove.Signed.class,
              "asked",
              move ->
                  move instanceof TaskMove.Signed signed
                      && signed.sign() instanceof SessionSign.Asked)
          .when((active, _) -> active.state(REPORT) == AgentReport.PLAIN)
          .emitFor(ProgressRegions::signs)
          .raise(stamps)
          .internal();
      signed(chart, from, "called", SessionPhase.WORKING, SessionSign.Called.class);
      signed(chart, from, "tool used", SessionPhase.WORKING, SessionSign.ToolUsed.class);
      signed(chart, from, "reported", from, SessionSign.Reported.class);
      signed(chart, from, "log named", from, SessionSign.LogNamed.class);
      read(chart, from, "read", turnsEnd.contains(from) ? SessionPhase.QUIET : from, false);
      read(chart, from, "read found no process", SessionPhase.GONE, true);
      signed(chart, from, "ended", SessionPhase.GONE, SessionSign.Ended.class);
      signed(chart, from, "restarted", SessionPhase.IDLE, SessionSign.Restarted.class);
      if (turnsEnd.contains(from)) {
        signed(chart, from, "turn ended", SessionPhase.IDLE, SessionSign.TurnEnded.class);
      }
      if (turnsEnd.contains(from) || from == SessionPhase.FAILED) {
        signed(chart, from, "turn failed", SessionPhase.FAILED, SessionSign.TurnFailed.class);
      }
    }
  }

  private void startedOver(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, SessionPhase from) {
    TransitionBuilder<TaskMove, ChartFacts, TaskEffect, SessionPhase> over =
        chart
            .transitions()
            .onMatching(
                SESSION,
                from,
                TaskMove.SessionStartedOver.class,
                "started over",
                new TaskMove.SessionStartedOver()::equals)
            .emit(new TaskEffect.RestartsSession());
    if (from == SessionPhase.NONE) {
      over.internal();
    } else {
      over.to(SessionPhase.NONE);
    }
  }

  private void read(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      SessionPhase from,
      String label,
      SessionPhase to,
      boolean processGone) {
    TransitionBuilder<TaskMove, ChartFacts, TaskEffect, SessionPhase> edge =
        chart
            .transitions()
            .onMatching(
                SESSION,
                from,
                TaskMove.Signed.class,
                label,
                move ->
                    move instanceof TaskMove.Signed signed
                        && signed.sign() instanceof SessionSign.Read read
                        && read.processGone() == processGone)
            .emitFor(move -> new TaskEffect.Signs(((TaskMove.Signed) move).sign()));
    if (from == to) {
      edge.internal();
    } else {
      edge.to(to);
    }
  }

  private void signed(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      SessionPhase from,
      String label,
      SessionPhase to,
      Class<? extends SessionSign> kind) {
    TransitionBuilder<TaskMove, ChartFacts, TaskEffect, SessionPhase> edge =
        chart
            .transitions()
            .onMatching(
                SESSION,
                from,
                TaskMove.Signed.class,
                label,
                move -> move instanceof TaskMove.Signed signed && kind.isInstance(signed.sign()))
            .emitFor(move -> new TaskEffect.Signs(((TaskMove.Signed) move).sign()));
    if (from == to) {
      edge.internal();
    } else {
      edge.to(to);
    }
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

  private void becomes(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, AgentReport from) {
    for (AgentReport means : AgentReport.values()) {
      if (means != from) {
        said(
            chart,
            from,
            "said " + means,
            means,
            TaskMove.Said.class,
            move -> move instanceof TaskMove.Said said && said.means() == means,
            ALWAYS);
        said(
            chart,
            from,
            "stamped " + means,
            means,
            TaskMove.Stamped.class,
            move -> move instanceof TaskMove.Stamped stamped && stamped.means() == means,
            ALWAYS);
      }
    }
  }

  private void clears(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, AgentReport from) {
    said(
        chart,
        from,
        "verified",
        AgentReport.PLAIN,
        TaskMove.Verified.class,
        TaskMove.Verified.class::isInstance,
        ALWAYS);
    chart
        .transitions()
        .always(REPORT, from)
        .whenActive(LifecycleEdges::deployFreed)
        .emit(new TaskEffect.Reports(AgentReport.PLAIN))
        .to(AgentReport.PLAIN);
  }

  private void said(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      AgentReport from,
      String label,
      AgentReport to,
      Class<? extends TaskMove> kind,
      Predicate<TaskMove> matches,
      Guard<TaskMove> when) {
    TransitionBuilder<TaskMove, ChartFacts, TaskEffect, AgentReport> edge =
        chart
            .transitions()
            .onMatching(REPORT, from, kind, label, matches)
            .when(when)
            .emit(new TaskEffect.Reports(to));
    if (from == to) {
      edge.internal();
    } else {
      edge.to(to);
    }
  }
}
