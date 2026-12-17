package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestSessionScreensBuilder() {

  public static TestSessionScreensBuilder sessionScreens() {
    return new TestSessionScreensBuilder();
  }

  public SessionScreens build(
      StateService state, WindowScreen windowScreen, AgentRoles roles, AgentWindows windows) {
    return new SessionScreens(state, windowScreen, roles, windows);
  }
}
