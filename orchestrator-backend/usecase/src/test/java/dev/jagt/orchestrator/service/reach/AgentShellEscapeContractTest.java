package dev.jagt.orchestrator.service.reach;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.reach.ShellEscapeReach;
import org.junit.jupiter.api.Test;

abstract class AgentShellEscapeContractTest {

  abstract ShellEscapeReach cliWithShellEscape();

  abstract ShellEscapeReach cliWithoutShellEscape();

  @Test
  void isReadyWhereTheCliHasOneShellEscape() {
    assertThat(cliWithShellEscape().ready()).isTrue();
  }

  @Test
  void isNotReadyWhereTheCliHasNone() {
    assertThat(cliWithoutShellEscape().ready()).isFalse();
  }
}
