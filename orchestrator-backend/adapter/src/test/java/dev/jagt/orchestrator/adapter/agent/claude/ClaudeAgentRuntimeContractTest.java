package dev.jagt.orchestrator.adapter.agent.claude;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import org.junit.jupiter.api.Test;

abstract class ClaudeAgentRuntimeContractTest {

  abstract AgentRuntime runtime();

  @Test
  void runtimeHasDisplayName() {
    assertThat(runtime().displayName()).isNotBlank();
  }

  @Test
  void aRuntimeOffersNoModelTwice() {
    assertThat(runtime().models()).doesNotHaveDuplicates();
  }

  @Test
  void aRuntimeOffersNoEffortTwice() {
    assertThat(runtime().efforts()).doesNotHaveDuplicates();
  }
}
