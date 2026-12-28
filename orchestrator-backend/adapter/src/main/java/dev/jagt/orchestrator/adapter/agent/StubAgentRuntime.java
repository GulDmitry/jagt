package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * The one non-deterministic participant an end-to-end assertion has to replace. Writes NO agent
 * config: a scripted agent POSTs to {@code /mcp} itself.
 */
@Component
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "stub")
public class StubAgentRuntime implements AgentRuntime {

  @Override
  public String cli() {
    return "stub";
  }

  @Override
  public String displayName() {
    return "Stub";
  }
}
