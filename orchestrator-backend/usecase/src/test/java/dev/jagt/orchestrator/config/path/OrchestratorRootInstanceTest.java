package dev.jagt.orchestrator.config.path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OrchestratorRootInstanceTest {

  @Test
  void keepsTheLiveDataFolderAndConfigFileWhenNoInstanceIsNamed(@TempDir Path home) {
    FakeHost host = FakeHost.machine().withHome(home);
    String[] args = {"--orchestrator.root=/opt/jagt"};

    assertThat(OrchestratorRoot.dataOutside(args, host)).isEqualTo(home.resolve(".jagt/data"));
    assertThat(OrchestratorRoot.configFileOutside(args, host))
        .isEqualTo(Path.of("/opt/jagt/jagt.yml"));
  }

  @Test
  void putsCopysDataFolderAndConfigFileUnderItsOwnFolderInTheHome(@TempDir Path home) {
    FakeHost host = FakeHost.machine().withHome(home);
    String[] args = {"--orchestrator.root=/opt/jagt", "--orchestrator.instance=t1"};

    assertThat(OrchestratorRoot.dataOutside(args, host))
        .isEqualTo(home.resolve(".jagt/instances/t1/data"));
    assertThat(OrchestratorRoot.configFileOutside(args, host))
        .isEqualTo(home.resolve(".jagt/instances/t1/jagt.yml"));
  }

  @Test
  void leavesCopyTheConfigFileItWasGivenByName(@TempDir Path home) {
    FakeHost host = FakeHost.machine().withHome(home);
    String[] args = {"--orchestrator.instance=t1", "--orchestrator.config-file=/x/own.yml"};

    assertThat(OrchestratorRoot.configFileOutside(args, host)).isEqualTo(Path.of("/x/own.yml"));
  }

  @Test
  void readsTheInstanceFromTheEnvironmentWhenNoArgumentNamesIt() {
    HostMachine host = mock(HostMachine.class);
    when(host.env("ORCHESTRATOR_INSTANCE")).thenReturn(Optional.of("t2"));

    assertThat(InstanceHome.named(new String[0], host).name()).isEqualTo("t2");
  }

  @Test
  void refusesAnInstanceNameThatIsNoFolderName() {
    HostMachine host = mock(HostMachine.class);

    assertThat(InstanceHome.refusal(new String[] {"--orchestrator.instance=../live"}, host))
        .hasValueSatisfying(message -> assertThat(message).contains("../live"));
  }

  @Test
  void refusesNothingWhenNoInstanceIsNamed() {
    HostMachine host = mock(HostMachine.class);
    when(host.env("ORCHESTRATOR_INSTANCE")).thenReturn(Optional.empty());

    assertThat(InstanceHome.refusal(new String[0], host)).isEmpty();
  }

  @Test
  void prefersTheArgumentToTheEnvironment() {
    HostMachine host = mock(HostMachine.class);
    when(host.env("ORCHESTRATOR_INSTANCE")).thenReturn(Optional.of("t2"));

    assertThat(InstanceHome.named(new String[] {"--orchestrator.instance=t1"}, host).name())
        .isEqualTo("t1");
  }

  @Test
  void namesTheDataFolderKeptInTheRootAsTheLiveOneOnlyWhenItHoldsState(
      @TempDir Path root, @TempDir Path home) throws java.io.IOException {
    java.nio.file.Files.createDirectories(root.resolve("data/jagt"));
    java.nio.file.Files.writeString(root.resolve("data/jagt/state.json"), "{}");

    assertThat(OrchestratorRoot.liveData(root, home)).isEqualTo(root.resolve("data"));
  }

  @Test
  void namesTheHomeDataFolderAsTheLiveOneWhenTheRootHoldsNoState(
      @TempDir Path root, @TempDir Path home) {
    assertThat(OrchestratorRoot.liveData(root, home)).isEqualTo(home.resolve(".jagt/data"));
  }
}
