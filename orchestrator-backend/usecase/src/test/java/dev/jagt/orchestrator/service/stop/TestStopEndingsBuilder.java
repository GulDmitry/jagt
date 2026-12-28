package dev.jagt.orchestrator.service.stop;

import dev.jagt.orchestrator.service.StateService;
import java.time.Clock;

public record TestStopEndingsBuilder() {

  public static TestStopEndingsBuilder stopEndings() {
    return new TestStopEndingsBuilder();
  }

  public StopEndings build(StateService state, Clock clock) {
    return new StopEndings(state, clock);
  }
}
