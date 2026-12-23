package dev.jagt.orchestrator.service.turn;

import dev.jagt.orchestrator.service.StateService;

public record TestTurnMarksBuilder() {

  public static TestTurnMarksBuilder turnMarks() {
    return new TestTurnMarksBuilder();
  }

  public TurnMarks build(StateService state) {
    return new TurnMarks(state);
  }
}
