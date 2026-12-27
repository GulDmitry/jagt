package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class McpReadsTest {

  @Test
  void namesOnlyTheMcpToolsOfTheHumansAllowedOnes() {
    List<String> named = McpReads.mcpNamed(List.of("Bash(git log:*)", "mcp__acme__get_issue"));

    assertThat(named).containsExactly("mcp__acme__get_issue");
  }

  @Test
  void widensBareServerToItsReadsAlone() {
    List<String> named = McpReads.mcpNamed(List.of("mcp__acme"));

    assertThat(named).doesNotContain("mcp__acme").contains("mcp__acme__get*");
  }
}
