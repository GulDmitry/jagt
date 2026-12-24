package dev.jagt.orchestrator.adapter.macos;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Supervisor;
import dev.jagt.orchestrator.port.host.Supervisor.Supervision;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

abstract class LaunchdSupervisorContractTest {

  abstract Supervisor supervisor();

  abstract Path stagedJar();

  @Test
  void supervisorIsPresent() {
    assertThat(supervisor().present()).isTrue();
  }

  @Test
  void restartBeforeAnyInstallIsRefused() {
    assertThat(supervisor().restart()).isInstanceOf(Supervision.Refused.class);
  }

  @Test
  void jarThatIsNotStagedIsRefused() {
    assertThat(supervisor().install(stagedJar().resolveSibling("app.jar")))
        .isInstanceOf(Supervision.Refused.class);
  }

  @Test
  void installOfTheStagedJarHandsOverToTheSupervisor() {
    assertThat(supervisor().install(stagedJar())).isInstanceOf(Supervision.Handover.class);
  }

  @Test
  void restartAfterInstallIsDone() {
    supervisor().install(stagedJar());

    assertThat(supervisor().restart()).isInstanceOf(Supervision.Done.class);
  }
}
