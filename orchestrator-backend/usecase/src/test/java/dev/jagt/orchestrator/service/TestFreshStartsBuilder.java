package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestFreshStartsBuilder() {

  public static TestFreshStartsBuilder freshStarts() {
    return new TestFreshStartsBuilder();
  }

  public FreshStarts build(
      AgentWindows windows,
      DraftReads drafts,
      StateService state,
      AgentRoles roles,
      CarriedBlock carried) {
    return new FreshStarts(windows, drafts, state, roles, carried);
  }
}
