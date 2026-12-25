package dev.jagt.orchestrator.adapter.agent.opencode;

import static dev.jagt.orchestrator.adapter.agent.TestMcpEndpointBuilder.mcpEndpoint;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import lombok.With;

@With
public record TestOpenCodeRuntimeBuilder(OpenCodeProperties properties, String mcpUrl) {

  public static TestOpenCodeRuntimeBuilder openCodeRuntime() {
    return new TestOpenCodeRuntimeBuilder(
        OpenCodeProperties.defaults(), "http://127.0.0.1:8290/mcp");
  }

  Driver build(SessionBrief brief) {
    return new Driver(
        new OpenCodeLaunch(brief, properties),
        new OpenCodeProvisioning(properties, mcpEndpoint().withUrl(mcpUrl).build()));
  }

  record Driver(AgentLaunch launch, AgentProvisioning provisioning) {}
}
