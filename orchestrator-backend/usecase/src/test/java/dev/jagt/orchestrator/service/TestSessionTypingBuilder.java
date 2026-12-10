package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestSessionTypingBuilder() {

  public static TestSessionTypingBuilder sessionTyping() {
    return new TestSessionTypingBuilder();
  }

  public SessionTyping build(
      StateService state,
      WindowInput windowInput,
      AgentRuntime runtime,
      AgentRoles roles,
      AgentWindows windows,
      DraftReads drafts,
      SessionRelay relay) {
    return new SessionTyping(state, windowInput, runtime, roles, windows, drafts, relay);
  }
}
