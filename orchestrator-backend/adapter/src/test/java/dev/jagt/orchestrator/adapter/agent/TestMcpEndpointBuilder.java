package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.config.declared.EndpointProperties;
import lombok.With;

@With
public record TestMcpEndpointBuilder(String url) {

  public static TestMcpEndpointBuilder mcpEndpoint() {
    return new TestMcpEndpointBuilder("http://127.0.0.1:8290/mcp");
  }

  public McpEndpoint build() {
    return new McpEndpoint(new EndpointProperties(url, null, null), 8290);
  }
}
