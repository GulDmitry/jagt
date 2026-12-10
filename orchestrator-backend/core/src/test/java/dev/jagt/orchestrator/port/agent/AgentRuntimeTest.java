package dev.jagt.orchestrator.port.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AgentRuntimeTest {

  @Test
  void offersNoModelOrTierByDefault() {
    AgentRuntime runtime = () -> "minimal";

    assertThat(runtime.models()).isEmpty();
    assertThat(runtime.tiers()).isEmpty();
  }
}
