package dev.jagt.orchestrator.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Supervisor.Supervision;
import org.junit.jupiter.api.Test;

class NoSupervisorTest {

  @Test
  void isNotPresentAndRefusesRestartNamingTheKeyThatEnablesIt() {
    NoSupervisor supervisor = new NoSupervisor();

    assertThat(supervisor.present()).isFalse();
    assertThat(supervisor.restart())
        .isInstanceOfSatisfying(
            Supervision.Refused.class,
            refused -> assertThat(refused.sentence()).contains("`supervisor`"));
  }
}
