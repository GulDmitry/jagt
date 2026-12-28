package dev.jagt.orchestrator.config.session;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VisualizeConfigTest {

  @Test
  void visualizeIsOffUnlessTheHumanTurnedItOn() {
    assertThat(AgentConfig.defaults().visualizeOrDefault().enabledOrDefault()).isFalse();
    assertThat(new VisualizeConfig(true, null).enabledOrDefault()).isTrue();
  }
}
