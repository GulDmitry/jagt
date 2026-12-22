package dev.jagt.orchestrator.startup.instance;

import static dev.jagt.orchestrator.config.path.TestInstancePropertiesBuilder.instanceProperties;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FilesRefusalsTest {

  @Test
  void asksNothingOfTheLiveInstance(@TempDir Path home, @TempDir Path root) {
    OrchestratorProperties properties =
        OrchestratorProperties.defaults()
            .withRoot(root.toString())
            .withData(home.resolve(".jagt/data").toString());

    assertThat(
            new FilesRefusals(new OrchestratorPaths(properties, FakeHost.machine().withHome(home)))
                .problems())
        .isEmpty();
  }

  @Test
  void acceptsCopyWithItsOwnFolderAndConfigFile(@TempDir Path home, @TempDir Path root) {
    OrchestratorProperties properties =
        instanceProperties()
            .withRoot(root.toString())
            .withInstance("t1")
            .withData(home.resolve(".jagt/instances/t1/data").toString())
            .withConfigFile(home.resolve(".jagt/instances/t1/jagt.yml").toString())
            .build();

    assertThat(
            new FilesRefusals(new OrchestratorPaths(properties, FakeHost.machine().withHome(home)))
                .problems())
        .isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {".jagt/data", ".jagt/data/inside", ".jagt"})
  void refusesCopyWhoseDataFolderIsOrHoldsOrLiesInTheLiveOne(
      String data, @TempDir Path home, @TempDir Path root) {
    OrchestratorProperties properties =
        instanceProperties()
            .withRoot(root.toString())
            .withInstance("t1")
            .withData(home.resolve(data).toString())
            .withStateFile(home.resolve("own-state.json").toString())
            .withConfigFile(home.resolve("own.yml").toString())
            .build();

    assertThat(
            new FilesRefusals(new OrchestratorPaths(properties, FakeHost.machine().withHome(home)))
                .problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.data");
  }

  @Test
  void refusesCopyWhoseStateFileLiesInTheLiveDataFolder(@TempDir Path home, @TempDir Path root) {
    OrchestratorProperties properties =
        instanceProperties()
            .withRoot(root.toString())
            .withInstance("t1")
            .withData(home.resolve("own").toString())
            .withConfigFile(home.resolve("own.yml").toString())
            .withStateFile(home.resolve(".jagt/data/jagt/state.json").toString())
            .build();

    assertThat(
            new FilesRefusals(new OrchestratorPaths(properties, FakeHost.machine().withHome(home)))
                .problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.state-file");
  }

  @Test
  void refusesCopyThatReadsTheRootsConfigFile(@TempDir Path home, @TempDir Path root) {
    OrchestratorProperties properties =
        instanceProperties()
            .withRoot(root.toString())
            .withInstance("t1")
            .withData(home.resolve("own").toString())
            .build();

    assertThat(
            new FilesRefusals(new OrchestratorPaths(properties, FakeHost.machine().withHome(home)))
                .problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.config-file");
  }
}
