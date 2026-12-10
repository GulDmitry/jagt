package dev.jagt.orchestrator.port.agent.role;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AgentScreenTest {

  @Test
  void holdsNoDraftWhereTheRuntimeCannotReadOne() {
    assertThat(new AgentScreen() {}.holdsDraft("> half a sent")).isFalse();
  }
}
