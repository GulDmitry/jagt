package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.ASK;
import static dev.jagt.orchestrator.flow.RegionIds.REPORT;
import static dev.jagt.orchestrator.flow.RegionIds.SESSION;

import dev.jagt.orchestrator.flow.session.AskStamp;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.statechart.StatechartBuilder;
import dev.jagt.statechart.TransitionBuilder;
import java.util.EnumSet;
import java.util.Set;

/** The region of a task's session: the signs it gives and the phases they lead to. */
final class SessionRegions {

  private final Composition composition;

  SessionRegions(Composition composition) {
    this.composition = composition;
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
          .emitFor(SessionRegions::signs)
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
          .emitFor(SessionRegions::signs)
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

  private static TaskEffect signs(TaskMove move) {
    return new TaskEffect.Signs(((TaskMove.Signed) move).sign());
  }
}
