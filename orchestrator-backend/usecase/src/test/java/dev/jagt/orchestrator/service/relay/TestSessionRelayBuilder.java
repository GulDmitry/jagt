package dev.jagt.orchestrator.service.relay;

import dev.jagt.orchestrator.service.FreshStarts;
import dev.jagt.orchestrator.service.RelayDelivery;
import dev.jagt.orchestrator.service.StateService;
import lombok.With;

@With
public record TestSessionRelayBuilder() {

  public static TestSessionRelayBuilder sessionRelay() {
    return new TestSessionRelayBuilder();
  }

  public SessionRelay build(
      StateService state, FreshStarts starts, RelayDelivery delivery, InstructionWriter writer) {
    return new SessionRelay(state, starts, delivery, writer);
  }
}
