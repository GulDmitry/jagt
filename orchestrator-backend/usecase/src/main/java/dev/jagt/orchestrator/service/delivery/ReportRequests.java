package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The requests a report lands with: those jagt opened, then those the host holds unrecorded. */
@Component
@RequiredArgsConstructor
public class ReportRequests {

  private final JagtDeliveries deliveries;
  private final SessionRequests sessions;

  /** A refusal of either is an exception carrying its cause. */
  public AgentStatusMessage carried(AgentStatusMessage said, String taskId) {
    return sessions.linked(deliveries.delivered(said, taskId), taskId);
  }
}
