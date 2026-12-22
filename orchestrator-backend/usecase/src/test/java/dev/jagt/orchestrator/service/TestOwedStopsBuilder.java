package dev.jagt.orchestrator.service;

import java.time.Clock;
import lombok.With;

@With
public record TestOwedStopsBuilder() {

  public static TestOwedStopsBuilder owedStops() {
    return new TestOwedStopsBuilder();
  }

  public OwedStops build(StateService state, Clock clock) {
    return new OwedStops(state, clock);
  }
}
