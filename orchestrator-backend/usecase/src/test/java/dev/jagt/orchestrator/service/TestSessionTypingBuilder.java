package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.relay.SessionRelay;
import lombok.With;

@With
public record TestSessionTypingBuilder() {

  public static TestSessionTypingBuilder sessionTyping() {
    return new TestSessionTypingBuilder();
  }

  public SessionTyping build(
      StateService state, SessionActivity activity, SessionKeyboard keyboard, SessionRelay relay) {
    return new SessionTyping(state, activity, keyboard, relay);
  }
}
