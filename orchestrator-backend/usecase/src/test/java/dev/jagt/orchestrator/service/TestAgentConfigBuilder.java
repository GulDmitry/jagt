package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.Rung;
import java.util.List;
import java.util.Map;
import lombok.With;

@With
public record TestAgentConfigBuilder(List<Rung> ladder, Map<String, Integer> routes) {

  public static TestAgentConfigBuilder agentConfig() {
    return new TestAgentConfigBuilder(
        List.of(new Rung("", "haiku", ""), new Rung("", "sonnet", ""), new Rung("", "opus", "")),
        Map.of());
  }

  public ConfigFile build() {
    return ConfigFile.defaults()
        .withAgent(
            ConfigFile.AgentConfig.defaults()
                .withSelection(new ConfigFile.AgentConfig.Models(null, ladder, routes)));
  }
}
