package dev.jagt.orchestrator.flow;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import lombok.With;

/** The reports of one store, run on the built-in chart by a clock that stands still. */
@With
public record TestFlowReportsBuilder(long millis) {

  public static TestFlowReportsBuilder reports() {
    return new TestFlowReportsBuilder(0);
  }

  public FlowReports build(ReducingStore store) {
    TaskChart chart = new TaskChart(Composition.builtIn());
    return new FlowReports(
        store,
        Clock.fixed(Instant.ofEpochMilli(millis), ZoneOffset.UTC),
        new Checkers(chart),
        new FlowRules(chart));
  }
}
