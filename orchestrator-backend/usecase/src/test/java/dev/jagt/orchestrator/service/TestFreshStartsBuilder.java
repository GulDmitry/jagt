package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.SessionRoles;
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
      SessionRoles roles,
      CarriedBlock carried) {
    return new FreshStarts(windows, drafts, state, roles, carried);
  }
}
