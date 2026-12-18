package dev.jagt.orchestrator.adapter.replay;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ReplayAgentRuntimeTest {

  @Test
  void replayedSessionIsNamedReplay() {
    assertThat(new ReplayAgentRuntime().displayName()).isEqualTo("Replay");
  }

  @Test
  void answersTheCliNameReplay() {
    assertThat(new ReplayAgentRuntime().cli()).isEqualTo("replay");
  }
}
