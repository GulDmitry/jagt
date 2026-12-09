package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.adapter.agent.ClaudeContext;
import dev.jagt.orchestrator.adapter.agent.ClaudeEndpoints;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.adapter.agent.HookEndpoint;
import dev.jagt.orchestrator.adapter.agent.McpEndpoint;
import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.role.SessionBrief;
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

  public ClaudeAgentRuntime build(Clock clock) {
    ClaudeContext context =
        new ClaudeContext(
            new SessionBrief(
                new OrchestratorPaths(
                    OrchestratorProperties.defaults().withRoot(briefRoot), FakeHost.machine())),
            properties,
            new ClaudeEndpoints(
                new McpEndpoint("http://localhost:8290/mcp"),
                new HookEndpoint(
                    "http://127.0.0.1:8290/api/agent/session", "http://127.0.0.1:8290/api/agent")),
            clock,
            FakeHost.machine());
    ClaudeFiles files = new ClaudeFiles();
    ClaudeTranscript transcript = new ClaudeTranscript(context);
    return new ClaudeAgentRuntime(
        new ClaudeLaunch(context, transcript),
        new ClaudeProvisioning(context, files),
        files,
        new ClaudeSessionRoles(new ClaudeScreen(), transcript, new ClaudeWords()));
  }
}
