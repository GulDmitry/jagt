package dev.jagt.orchestrator.adapter.assistant.reach;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ListedServerTest {

  @Test
  void readsTheNameAndTheVerdictOfOneMarkedServerLine() {
    var server = ListedServer.parse("jira: npx jira-mcp - ✓ Connected");

    assertThat(server).contains(new ListedServer("jira", "Connected"));
  }

  @Test
  void readsNoServerFromLineWithoutMarkedVerdict() {
    assertThat(ListedServer.parse(": start - plain words")).isEmpty();
  }

  @Test
  void readsNoServerFromLineWithoutName() {
    assertThat(ListedServer.parse("Checking MCP server health - ✓ done")).isEmpty();
  }
}
