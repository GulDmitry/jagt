package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Clock;
import java.time.Instant;
import lombok.With;

/** The reports of one store, run on the built-in chart by a clock that stands still. */
@With
public record TestFlowReportsBuilder(long millis) {

  public static TestFlowReportsBuilder reports() {
    return new TestFlowReportsBuilder(0);
  }

  private Clock clock() {
    return new FakeClock(Instant.ofEpochMilli(millis));
  }

  public FlowReports build(ReducingStore store) {
    TaskChart chart = new TaskChart(Composition.builtIn());
    Checkers checkers = new Checkers(chart);
    return new FlowReports(
        store, checkers, new ReportRules(chart), new ReportWrites(clock(), checkers));
  }

  public TaskReducer reducer() {
    return new TaskReducer(
        new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});
  }

  public StandingClaims claims(ReducingStore store) {
    return new StandingClaims(store, clock(), build(store));
  }

  public DeployReports deploys(ReducingStore store) {
    return new DeployReports(store, clock());
  }

  public Reconciliations reconciliations(ReducingStore store) {
    return new Reconciliations(store, clock());
  }
}
