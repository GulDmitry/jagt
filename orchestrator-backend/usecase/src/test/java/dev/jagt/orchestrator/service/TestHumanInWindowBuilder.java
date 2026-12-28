package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.SessionRoles;
import lombok.With;

@With
public record TestHumanInWindowBuilder() {

  public static TestHumanInWindowBuilder humanInWindow() {
    return new TestHumanInWindowBuilder();
  }

  public HumanInWindow build(
      AgentWindows windows, DraftReads drafts, StateService state, SessionRoles roles) {
    return new HumanInWindow(windows, drafts, state, roles);
  }
}
