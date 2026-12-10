package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestRelayDeliveryBuilder() {

  public static TestRelayDeliveryBuilder relayDelivery() {
    return new TestRelayDeliveryBuilder();
  }

  public RelayDelivery build(
      TaskWindows taskWindows,
      WindowInput windowInput,
      AgentRoles roles,
      AgentWindows windows,
      DraftReads drafts,
      FreshStarts starts,
      SessionNudges nudges) {
    return new RelayDelivery(taskWindows, windowInput, roles, windows, drafts, starts, nudges);
  }
}
