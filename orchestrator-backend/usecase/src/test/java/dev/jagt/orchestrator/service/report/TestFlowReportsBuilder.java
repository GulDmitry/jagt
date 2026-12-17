package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.report.TestCheckersBuilder.checkers;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.flow.ReportWrites;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.testing.FakeClock;
import lombok.With;

@With
public record TestFlowReportsBuilder() {

  public static TestFlowReportsBuilder flowReports() {
    return new TestFlowReportsBuilder();
  }

  public FlowReports build(StateService state) {
    TaskChart chart = new TaskChart(Composition.builtIn());
    return new FlowReports(
        state,
        checkers().build(),
        new ReportRules(chart),
        new ReportWrites(new FakeClock(), checkers().build()));
  }
}
