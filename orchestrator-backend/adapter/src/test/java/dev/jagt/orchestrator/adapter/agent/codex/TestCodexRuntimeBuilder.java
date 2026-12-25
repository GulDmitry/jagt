package dev.jagt.orchestrator.adapter.agent.codex;

import static dev.jagt.orchestrator.adapter.agent.TestMcpEndpointBuilder.mcpEndpoint;

import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import lombok.With;

@With
public record TestCodexRuntimeBuilder(String mcpUrl) {

  public static TestCodexRuntimeBuilder codexRuntime() {
    return new TestCodexRuntimeBuilder("http://127.0.0.1:8290/mcp");
  }

  Driver build(SessionBrief brief) {
    return new Driver(
        new CodexLaunch(brief, CodexProperties.defaults()),
        new CodexProvisioning(mcpEndpoint().withUrl(mcpUrl).build()),
        new CodexTranscript(),
        new SharedKnowledgeFiles());
  }

  record Driver(
      AgentLaunch launch,
      AgentProvisioning provisioning,
      AgentTranscript transcript,
      AgentFiles files) {}
}
