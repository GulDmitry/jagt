package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SessionTurnCaseTest {

  @Test
  void everyShippedShipCaseExpectsCiPolling() {
    var cases = SessionTurnCase.all();

    assertThat(cases)
        .filteredOn(turn -> "ship".equals(turn.step()))
        .isNotEmpty()
        .allSatisfy(turn -> assertThat(turn.expect().status()).isEqualTo("CI_POLLING"));
  }
}
