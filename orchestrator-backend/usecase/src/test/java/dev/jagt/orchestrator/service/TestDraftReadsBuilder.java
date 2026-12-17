package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestDraftReadsBuilder() {

  public static TestDraftReadsBuilder draftReads() {
    return new TestDraftReadsBuilder();
  }

  public DraftReads build(
      ConfigService config, WindowScreen windowScreen, WindowInput windowInput, AgentRoles roles) {
    return new DraftReads(config, windowScreen, windowInput, roles);
  }
}
