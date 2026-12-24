package dev.jagt.orchestrator.service.reach;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.reach.ScenarioReach;
import org.junit.jupiter.api.Test;

abstract class ScenarioReadinessContractTest {

  abstract ScenarioReach roleOnWithWorkspace();

  abstract ScenarioReach roleOff();

  abstract ScenarioReach roleOnWithoutWorkspace();

  @Test
  void isReadyWhereTheRoleIsOnAndHoldsWorkspace() {
    assertThat(roleOnWithWorkspace().ready()).isTrue();
  }

  @Test
  void isNotReadyWhereTheRoleIsOff() {
    assertThat(roleOff().ready()).isFalse();
  }

  @Test
  void isNotReadyWhereTheRoleHoldsNoWorkspace() {
    assertThat(roleOnWithoutWorkspace().ready()).isFalse();
  }
}
