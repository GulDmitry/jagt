package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.declared.EndpointProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class McpEndpointTest {

  @Tag("scenario:config-keys/an-address-left-unset-follows-the-running-port")
  @Test
  void followsTheRunningPortWhenNoAddressIsWritten() {
    McpEndpoint endpoint = new McpEndpoint(new EndpointProperties(null, null, null), 9111);

    assertThat(endpoint.url()).isEqualTo("http://127.0.0.1:9111/mcp");
  }

  @Tag("scenario:config-keys/a-written-address-wins")
  @Test
  void keepsTheWrittenAddressWhateverThePortIs() {
    McpEndpoint endpoint =
        new McpEndpoint(new EndpointProperties("http://mcp.example.invalid/mcp", null, null), 9111);

    assertThat(endpoint.url()).isEqualTo("http://mcp.example.invalid/mcp");
  }
}
