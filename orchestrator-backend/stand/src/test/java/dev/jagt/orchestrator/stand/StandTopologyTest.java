package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StandTopologyTest {

  @Test
  void freePortIsHighLoopbackPort() {
    assertThat(StandTopology.freePort()).isGreaterThan(1023);
  }
}
