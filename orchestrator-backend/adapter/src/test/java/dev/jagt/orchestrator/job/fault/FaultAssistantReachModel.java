package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.adapter.assistant.reach.TestClaudeMcpReachBuilder.claudeMcpReach;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.adapter.agent.opencode.OpenCodeProperties;
import dev.jagt.orchestrator.adapter.assistant.reach.ClaudeMcpReach;
import dev.jagt.orchestrator.adapter.assistant.reach.LocalModelReach;
import dev.jagt.orchestrator.adapter.assistant.reach.McpConfigReach;
import dev.jagt.orchestrator.adapter.assistant.reach.ServedModels;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.config.LocalModelProperties;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServer;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeCommands;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;
import org.springframework.mock.env.MockEnvironment;

/** The jobs that read the agent CLI's MCP servers and config file and a local model endpoint. */
final class FaultAssistantReachModel {

  private static final String NO_CONFIG = "/run/secrets/no-such-mcp.json";
  private static final String DEAD_ENDPOINT = "http://127.0.0.1:1/v1";

  List<BackgroundJob> build(FakeCommands commands, FakeClock clock, Reach reach) {
    ClaudeMcpReach mcp =
        claudeMcpReach()
            .build(
                commands,
                () -> List.of(new RequiredMcpServer("tracker", "", "acme tracker")),
                reach,
                clock);
    return List.of(
        new McpConfigReach(
            new ClaudeProperties("", NO_CONFIG, "", List.of()), AssistantProperties.empty(), reach),
        new LocalModelReach(
            new OpenCodeProperties("", DEAD_ENDPOINT, "qwen", Map.of(), ""),
            LocalModelProperties.off(),
            reach,
            new ServedModels(HttpClient.newHttpClient(), new MockEnvironment())),
        mcp);
  }
}
