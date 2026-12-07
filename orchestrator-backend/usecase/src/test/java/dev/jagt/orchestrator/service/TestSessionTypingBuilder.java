package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.SessionHosting;
import lombok.With;

@With
public record TestSessionTypingBuilder() {

  public static TestSessionTypingBuilder sessionTyping() {
    return new TestSessionTypingBuilder();
  }

  public SessionTyping build(
      StateService state,
      SessionHosting hosting,
      AgentWindows windows,
      DraftReads drafts,
      SessionRelay relay) {
    return new SessionTyping(state, hosting, windows, drafts, relay);
  }
}
