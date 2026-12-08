package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.flow.ReportWrites;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.service.StateService;
import java.time.Clock;

public record TestFlowReportsBuilder() {

  public static TestFlowReportsBuilder flowReports() {
    return new TestFlowReportsBuilder();
  }

  public FlowReports build(StateService state, Clock clock) {
    TaskChart chart = new TaskChart(Composition.builtIn());
    Checkers checkers = new Checkers(chart);
    return new FlowReports(
        state, checkers, new ReportRules(chart), new ReportWrites(clock, checkers));
  }

  public StandingClaims claims(StateService state, Clock clock) {
    return new StandingClaims(state, clock, build(state, clock));
  }

  public DeployReports deploys(StateService state, Clock clock) {
    return new DeployReports(state, clock);
  }

  public Reconciliations reconciliations(StateService state, Clock clock) {
    return new Reconciliations(state, clock);
  }
}
