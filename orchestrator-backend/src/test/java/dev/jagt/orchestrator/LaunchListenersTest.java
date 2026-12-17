package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.surface.ui.Console;
import dev.jagt.orchestrator.surface.ui.log.LogFileRoll;
import dev.jagt.orchestrator.surface.ui.log.PortCheck;
import org.junit.jupiter.api.Test;

class LaunchListenersTest {

  @Test
  void launchesWithTheLogFileRollListenerRegistered() {
    assertThat(
            OrchestratorApplication.application(new Console(System.out, System.err)).getListeners())
        .hasAtLeastOneElementOfType(LogFileRoll.class);
  }

  @Test
  void launchesWithThePortCheckListenerRegistered() {
    assertThat(
            OrchestratorApplication.application(new Console(System.out, System.err)).getListeners())
        .hasAtLeastOneElementOfType(PortCheck.class);
  }
}
