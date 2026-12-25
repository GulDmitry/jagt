package dev.jagt.orchestrator.service;

import lombok.With;

@With
public record TestSessionRelayBuilder() {

  public static TestSessionRelayBuilder sessionRelay() {
    return new TestSessionRelayBuilder();
  }

  public SessionRelay build(
      StateService state, FreshStarts starts, RelayDelivery delivery, ContextAdditions additions) {
    return new SessionRelay(state, starts, delivery, additions);
  }
}
