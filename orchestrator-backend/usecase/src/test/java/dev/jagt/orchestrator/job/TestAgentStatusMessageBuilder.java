package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import java.util.Map;
import lombok.With;

@With
public record TestAgentStatusMessageBuilder(String message, String outcome) {

  public static TestAgentStatusMessageBuilder agentStatusMessage() {
    return new TestAgentStatusMessageBuilder("the endpoint is fine", "no_changes");
  }

  public AgentStatusMessage build() {
    return new AgentStatusMessage("IN_PROGRESS", message, outcome, null, Map.of());
  }
}
