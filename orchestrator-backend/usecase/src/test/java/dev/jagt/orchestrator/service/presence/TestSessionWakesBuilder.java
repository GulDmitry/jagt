package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.turn.TestTurnMarksBuilder.turnMarks;

import dev.jagt.orchestrator.service.StateService;
import java.time.Clock;

public record TestSessionWakesBuilder() {

  public static TestSessionWakesBuilder sessionWakes() {
    return new TestSessionWakesBuilder();
  }

  public SessionWakes build(StateService state, Clock clock) {
    return new SessionWakes(state, turnMarks().build(state), clock);
  }
}
