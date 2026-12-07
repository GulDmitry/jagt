package dev.jagt.orchestrator.service;

import lombok.With;

@With
public record TestSessionRelayBuilder() {

  public static TestSessionRelayBuilder sessionRelay() {
    return new TestSessionRelayBuilder();
  }

  public SessionRelay build(
      StateService state, AgentWindows windows, FreshStarts starts, RelayDelivery delivery) {
    return new SessionRelay(state, windows, starts, delivery);
  }
}
