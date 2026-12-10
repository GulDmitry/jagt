package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.SessionHost;
import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestRelayDeliveryBuilder() {

  public static TestRelayDeliveryBuilder relayDelivery() {
    return new TestRelayDeliveryBuilder();
  }

  public RelayDelivery build(
      SessionHost host,
      AgentRoles roles,
      AgentWindows windows,
      DraftReads drafts,
      FreshStarts starts,
      SessionNudges nudges) {
    return new RelayDelivery(host, roles, windows, drafts, starts, nudges);
  }
}
