package dev.jagt.orchestrator.service;

import lombok.With;

@With
public record TestRelayDeliveryBuilder() {

  public static TestRelayDeliveryBuilder relayDelivery() {
    return new TestRelayDeliveryBuilder();
  }

  public RelayDelivery build(
      AgentWindows windows,
      SessionActivity activity,
      DraftReads drafts,
      FreshStarts starts,
      SessionNudges nudges) {
    return new RelayDelivery(windows, activity, drafts, starts, nudges);
  }
}
