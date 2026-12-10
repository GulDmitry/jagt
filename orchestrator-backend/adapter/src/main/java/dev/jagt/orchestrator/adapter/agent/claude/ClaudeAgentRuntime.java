package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Claude's identity: its name and the models a session may ask for. */
@Component
@ConditionalOnProperty(
    name = "orchestrator.agent.cli",
    havingValue = "claude",
    matchIfMissing = true)
public class ClaudeAgentRuntime implements AgentRuntime {

  private static final List<String> MODELS = List.of("fable", "opus", "sonnet", "haiku");
  private static final List<String> TIERS = List.of("sonnet", "opus");

  @Override
  public String displayName() {
    return "Claude";
  }

  @Override
  public List<String> models() {
    return MODELS;
  }

  @Override
  public List<String> tiers() {
    return TIERS;
  }
}
