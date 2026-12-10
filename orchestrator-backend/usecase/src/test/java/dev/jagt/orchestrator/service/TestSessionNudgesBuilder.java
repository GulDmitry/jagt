package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestSessionNudgesBuilder() {

  public static TestSessionNudgesBuilder sessionNudges() {
    return new TestSessionNudgesBuilder();
  }

  public SessionNudges build(
      StateService state,
      WindowScreen windowScreen,
      WindowInput windowInput,
      AgentRoles roles,
      AgentWindows windows,
      DraftReads drafts,
      FreshStarts starts) {
    return new SessionNudges(state, windowScreen, windowInput, roles, windows, drafts, starts);
  }
}
