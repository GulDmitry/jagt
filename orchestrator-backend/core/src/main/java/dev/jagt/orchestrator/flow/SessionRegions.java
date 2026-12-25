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

/** The region of a task's session: the signs it gives and the phases they lead to. */
final class SessionRegions {

  private final Composition composition;

  SessionRegions(Composition composition) {
    this.composition = composition;
  }

  void sessions(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(SESSION, SessionPhase.initial());
    chart.states().datum(ASK, facts -> facts.stampedAsk() ? AskStamp.STAMPED : AskStamp.NONE);
    composition.roles().forEach(role -> role.declareBeneath(chart));
    TaskMove unstamps = new TaskMove.Stamped(AgentReport.PLAIN);
    TaskMove stamps = new TaskMove.Stamped(AgentReport.PERMISSION);
    for (SessionPhase from : SessionPhase.values()) {
      startedOver(chart, from);
      from.after(SessionSign.WorkStarted.class)
          .ifPresent(to -> workStartedClearingStamp(chart, from, to, unstamps));
      signed(chart, from, "work started", SessionSign.WorkStarted.class);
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
      signed(chart, from, "called", SessionSign.Called.class);
      signed(chart, from, "tool used", SessionSign.ToolUsed.class);
      signed(chart, from, "reported", SessionSign.Reported.class);
      signed(chart, from, "log named", SessionSign.LogNamed.class);
      read(chart, from, "read", false);
      read(chart, from, "read found no process", true);
      signed(chart, from, "ended", SessionSign.Ended.class);
      signed(chart, from, "restarted", SessionSign.Restarted.class);
      signed(chart, from, "turn ended", SessionSign.TurnEnded.class);
      signed(chart, from, "turn failed", SessionSign.TurnFailed.class);
    }
  }

  private void workStartedClearingStamp(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      SessionPhase from,
      SessionPhase to,
      TaskMove unstamps) {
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
            active.state(REPORT) == AgentReport.PERMISSION && active.datum(ASK) == AskStamp.STAMPED)
        .emitFor(SessionRegions::signs)
        .raise(unstamps)
        .to(to);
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
    if (from == SessionPhase.initial()) {
      over.internal();
    } else {
      over.to(SessionPhase.initial());
    }
  }

  private void read(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      SessionPhase from,
      String label,
      boolean processGone) {
    SessionPhase to = from.afterRead(processGone);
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
      Class<? extends SessionSign> kind) {
    from.after(kind).ifPresent(to -> signed(chart, from, label, to, kind));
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
