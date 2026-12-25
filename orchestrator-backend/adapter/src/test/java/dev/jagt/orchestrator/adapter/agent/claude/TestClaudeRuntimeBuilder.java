package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.TestHookEndpointBuilder.hookEndpoint;
import static dev.jagt.orchestrator.adapter.agent.TestMcpEndpointBuilder.mcpEndpoint;

import dev.jagt.orchestrator.adapter.agent.ClaudeContext;
import dev.jagt.orchestrator.adapter.agent.ClaudeEndpoints;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.testing.FakeHost;
import java.time.Clock;
import java.util.List;
import lombok.With;

@With
public record TestClaudeRuntimeBuilder(String briefRoot, ClaudeProperties properties) {

  public static TestClaudeRuntimeBuilder claudeRuntime() {
    return new TestClaudeRuntimeBuilder(
        "/no-brief", new ClaudeProperties("claude", "", "", List.of()));
  }

  Driver build(Clock clock) {
    ClaudeContext context =
        new ClaudeContext(
            new SessionBrief(
                new OrchestratorPaths(
                    OrchestratorProperties.defaults().withRoot(briefRoot), FakeHost.machine())),
            properties,
            new ClaudeEndpoints(
                mcpEndpoint().withUrl("http://localhost:8290/mcp").build(), hookEndpoint().build()),
            clock,
            FakeHost.machine());
    ClaudeFiles files = new ClaudeFiles();
    ClaudeTranscript transcript = new ClaudeTranscript(context);
    return new Driver(
        new ClaudeAgentRuntime(),
        new ClaudeLaunch(context, transcript),
        new ClaudeProvisioning(context, files),
        files,
        new ClaudeScreen(),
        transcript,
        new ClaudeWords());
  }

  record Driver(
      ClaudeAgentRuntime runtime,
      AgentLaunch launch,
      AgentProvisioning provisioning,
      AgentFiles files,
      AgentScreen screen,
      AgentTranscript transcript,
      AgentWords words) {}
}
