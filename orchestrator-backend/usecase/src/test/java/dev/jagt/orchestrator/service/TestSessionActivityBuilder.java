package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestSessionActivityBuilder() {

  public static TestSessionActivityBuilder sessionActivity() {
    return new TestSessionActivityBuilder();
  }

  public SessionActivity build(
      ConfigService config,
      StateService state,
      AgentRoles roles,
      AgentWindows windows,
      DraftReads drafts) {
    return new SessionActivity(config, state, roles, windows, drafts);
  }
}
