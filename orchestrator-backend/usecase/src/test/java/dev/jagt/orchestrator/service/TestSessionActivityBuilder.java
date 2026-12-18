package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.SessionRoles;
import lombok.With;

@With
public record TestSessionActivityBuilder() {

  public static TestSessionActivityBuilder sessionActivity() {
    return new TestSessionActivityBuilder();
  }

  public SessionActivity build(
      ConfigService config,
      StateService state,
      SessionRoles roles,
      AgentWindows windows,
      DraftReads drafts) {
    return new SessionActivity(config, state, roles, windows, drafts);
  }
}
