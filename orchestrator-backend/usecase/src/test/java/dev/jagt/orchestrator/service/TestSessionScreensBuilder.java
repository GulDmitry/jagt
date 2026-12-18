package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.SessionRoles;
import lombok.With;

@With
public record TestSessionScreensBuilder() {

  public static TestSessionScreensBuilder sessionScreens() {
    return new TestSessionScreensBuilder();
  }

  public SessionScreens build(
      StateService state, WindowScreen windowScreen, SessionRoles roles, AgentWindows windows) {
    return new SessionScreens(state, windowScreen, roles, windows);
  }
}
