package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.ConfigFile.AgentConfig;
import dev.jagt.orchestrator.service.ConfigFile.AgentConfig.Cadence;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConfigFileFreshStartCapTest {

  @Test
  void capsFreshStartsAtTenWhereNoneIsWritten() {
    assertThat(AgentConfig.defaults().freshStartCapOrDefault()).isEqualTo(10);
  }

  @ParameterizedTest
  @CsvSource({"3, 3", "1, 1", "0, 10", "-4, 10"})
  void takesTheWrittenCapOnlyFromOneUp(int written, int expected) {
    AgentConfig agent =
        AgentConfig.defaults()
            .withCadence(new Cadence(null, null, null, null, null, null, null, written));

    assertThat(agent.freshStartCapOrDefault()).isEqualTo(expected);
  }
}
