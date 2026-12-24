package dev.jagt.orchestrator.adapter.macos;

import dev.jagt.orchestrator.port.host.Supervisor;
import dev.jagt.orchestrator.testing.FakeSupervisor;
import java.nio.file.Path;

class LaunchdSupervisorFakeContractTest extends LaunchdSupervisorContractTest {

  private final Supervisor supervisor = new FakeSupervisor();

  @Override
  Supervisor supervisor() {
    return supervisor;
  }

  @Override
  Path stagedJar() {
    return Path.of("/staged/jagt-run.jar");
  }
}
