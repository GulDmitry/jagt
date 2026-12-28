package dev.jagt.orchestrator.port.agent.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RequiredMcpServerTest {

  @Test
  void theCodeHostsServerHoldsCycleStepsWork() {
    var server = new RequiredMcpServer(RequiredMcpServer.CODE_HOST, "", "acme gitlab");

    assertThat(server.holdsWork()).isTrue();
  }

  @Test
  void theTrackersServerOnlyShows() {
    var server = new RequiredMcpServer(RequiredMcpServer.TRACKER, "", "acme tracker");

    assertThat(server.holdsWork()).isFalse();
  }
}
