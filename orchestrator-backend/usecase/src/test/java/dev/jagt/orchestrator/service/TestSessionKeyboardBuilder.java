package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.service.session.SessionRoles;
import lombok.With;

@With
public record TestSessionKeyboardBuilder() {

  public static TestSessionKeyboardBuilder sessionKeyboard() {
    return new TestSessionKeyboardBuilder();
  }

  public SessionKeyboard build(
      WindowInput windowInput,
      AgentRuntime runtime,
      SessionRoles roles,
      AgentWindows windows,
      DraftReads drafts) {
    return new SessionKeyboard(windowInput, runtime, roles, windows, drafts);
  }
}
