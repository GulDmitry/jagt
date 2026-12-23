package dev.jagt.orchestrator.adapter.assistant.reach;

import static dev.jagt.orchestrator.adapter.assistant.reach.TestClaudeMcpSettingsBuilder.mcpSettings;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServers;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.testing.FakeHost;
import lombok.With;

@With
public record TestClaudeMcpProbeBuilder(ClaudeProperties claude, AssistantProperties assistant) {

  public static TestClaudeMcpProbeBuilder claudeMcpProbe() {
    return new TestClaudeMcpProbeBuilder(ClaudeProperties.defaults(), AssistantProperties.empty());
  }

  public ClaudeMcpHealthProbe build(
      ProcessRunner runner, RequiredMcpServers required, Reach reach) {
    return new ClaudeMcpHealthProbe(
        runner,
        mcpSettings().withClaude(claude).withAssistant(assistant).build(),
        required,
        reach,
        FakeHost.machine());
  }
}
