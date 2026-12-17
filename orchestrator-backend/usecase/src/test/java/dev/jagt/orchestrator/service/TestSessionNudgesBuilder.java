package dev.jagt.orchestrator.service;

import lombok.With;

@With
public record TestSessionNudgesBuilder() {

  public static TestSessionNudgesBuilder sessionNudges() {
    return new TestSessionNudgesBuilder();
  }

  public SessionNudges build(
      StateService state,
      AgentWindows windows,
      SessionActivity activity,
      DraftReads drafts,
      FreshStarts starts) {
    return new SessionNudges(state, windows, activity, drafts, starts);
  }
}
