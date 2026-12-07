package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.SessionHosting;
import lombok.With;

@With
public record TestRelayDeliveryBuilder() {

  public static TestRelayDeliveryBuilder relayDelivery() {
    return new TestRelayDeliveryBuilder();
  }

  public RelayDelivery build(
      SessionHosting hosting,
      AgentWindows windows,
      DraftReads drafts,
      FreshStarts starts,
      SessionNudges nudges) {
    return new RelayDelivery(hosting, windows, drafts, starts, nudges);
  }
}
