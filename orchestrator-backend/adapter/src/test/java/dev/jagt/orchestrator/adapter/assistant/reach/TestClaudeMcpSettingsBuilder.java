package dev.jagt.orchestrator.adapter.assistant.reach;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import lombok.With;

@With
public record TestClaudeMcpSettingsBuilder(ClaudeProperties claude, AssistantProperties assistant) {

  public static TestClaudeMcpSettingsBuilder mcpSettings() {
    return new TestClaudeMcpSettingsBuilder(
        ClaudeProperties.defaults(), AssistantProperties.empty());
  }

  public ClaudeMcpSettings build() {
    return new ClaudeMcpSettings(claude, assistant);
  }
}
