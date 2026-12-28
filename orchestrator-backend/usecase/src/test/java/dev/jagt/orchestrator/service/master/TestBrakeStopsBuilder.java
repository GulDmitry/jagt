package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestOwedStopsBuilder.owedStops;
import static dev.jagt.orchestrator.service.stop.TestStopEndingsBuilder.stopEndings;

import dev.jagt.orchestrator.service.StateService;
import java.time.Clock;

public record TestBrakeStopsBuilder() {

  public static TestBrakeStopsBuilder brakeStops() {
    return new TestBrakeStopsBuilder();
  }

  public BrakeStops build(StateService state, Clock clock) {
    return new BrakeStops(
        state, owedStops().build(state, clock), stopEndings().build(state, clock));
  }
}
