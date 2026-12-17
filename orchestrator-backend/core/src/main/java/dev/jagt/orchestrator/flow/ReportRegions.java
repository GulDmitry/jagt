package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.ALWAYS;
import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.REPORT;
import static dev.jagt.orchestrator.flow.StatusSets.HELD;

import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.statechart.Guard;
import dev.jagt.statechart.StatechartBuilder;
import dev.jagt.statechart.TransitionBuilder;
import java.util.function.Predicate;

/** The region of what the task's agent last said. */
final class ReportRegions {

  private ReportRegions() {}

  static void says(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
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

  private static void becomes(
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

  private static void clears(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, AgentReport from) {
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
        .whenActive(LifecycleGuards::deployFreed)
        .emit(new TaskEffect.Reports(AgentReport.PLAIN))
        .to(AgentReport.PLAIN);
  }

  private static void said(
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
