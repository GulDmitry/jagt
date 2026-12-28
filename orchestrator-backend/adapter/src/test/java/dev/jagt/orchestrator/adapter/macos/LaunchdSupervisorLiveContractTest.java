package dev.jagt.orchestrator.adapter.macos;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.Supervisor;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class LaunchdSupervisorLiveContractTest extends LaunchdSupervisorContractTest {

  private Supervisor supervisor;
  private Path staged;

  @BeforeEach
  void stagesJarAndSupervisor(@TempDir Path folder) throws IOException {
    staged = Files.createFile(folder.resolve("jagt-run.jar"));
    supervisor =
        new LaunchdSupervisor(
            new FakeProcesses().answeringInTurn(new Processes.Result(0, "501", "")),
            FakeHost.machine().withHome(folder));
  }

  @Override
  Supervisor supervisor() {
    return supervisor;
  }

  @Override
  Path stagedJar() {
    return staged;
  }
}
