package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestOpenCodeGateBuilder.openCodeGate;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.gate.ReadScopes;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import java.nio.file.Path;
import lombok.Getter;

/** The doubles an opencode headless run reads and writes through, and its read gate. */
@Getter
final class OpenCodeWorldModel {

  private final Processes processes = mock(Processes.class);
  private final UsageTracker usage = mock(UsageTracker.class);
  private final ReadScopes scopes = new ReadScopes();
  private final OpenCodeGate gate;

  OpenCodeWorldModel(Path state) {
    gate = openCodeGate().withState(state).build(mock(McpHealth.class), scopes);
  }
}
