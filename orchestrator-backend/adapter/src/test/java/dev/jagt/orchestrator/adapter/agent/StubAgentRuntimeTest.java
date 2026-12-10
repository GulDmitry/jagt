package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StubAgentRuntimeTest {

  @Test
  void namesItselfStub() {
    assertThat(new StubAgentRuntime().displayName()).isEqualTo("Stub");
  }
}
