package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.SessionHosting;
import lombok.With;

@With
public record TestSessionNudgesBuilder() {

  public static TestSessionNudgesBuilder sessionNudges() {
    return new TestSessionNudgesBuilder();
  }

  public SessionNudges build(
      StateService state,
      SessionHosting hosting,
      AgentWindows windows,
      DraftReads drafts,
      FreshStarts starts) {
    return new SessionNudges(state, hosting, windows, drafts, starts);
  }
}
