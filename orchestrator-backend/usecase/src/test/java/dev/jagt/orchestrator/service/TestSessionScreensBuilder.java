package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.SessionHosting;
import lombok.With;

@With
public record TestSessionScreensBuilder() {

  public static TestSessionScreensBuilder sessionScreens() {
    return new TestSessionScreensBuilder();
  }

  public SessionScreens build(StateService state, SessionHosting hosting, AgentWindows windows) {
    return new SessionScreens(state, hosting, windows);
  }
}
