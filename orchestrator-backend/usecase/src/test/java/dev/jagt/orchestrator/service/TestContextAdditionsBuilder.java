package dev.jagt.orchestrator.service;

import lombok.With;

@With
public record TestContextAdditionsBuilder() {

  public static TestContextAdditionsBuilder contextAdditions() {
    return new TestContextAdditionsBuilder();
  }

  public ContextAdditions build(AgentWindows windows, RelayDelivery delivery) {
    return new ContextAdditions(windows, delivery);
  }
}
