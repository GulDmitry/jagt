package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.host.SystemHost;
import org.junit.jupiter.api.Test;

class OrchestratorLaunchTest {

  @Test
  void passesNamedConfigFileOnceSoSpringDoesNotJoinItWithItself() {
    String[] launched =
        OrchestratorApplication.withConfigFile(
            new String[] {"--orchestrator.config-file=/opt/jagt.yml"}, new SystemHost());

    assertThat(launched)
        .filteredOn(arg -> arg.startsWith("--orchestrator.config-file="))
        .containsExactly("--orchestrator.config-file=/opt/jagt.yml");
  }

  @Test
  void pinsTheDefaultDataFolderOutsideTheNamedRoot() {
    String[] launched =
        OrchestratorApplication.withConfigFile(
            new String[] {"--orchestrator.root=/opt/jagt"}, new SystemHost());

    assertThat(launched)
        .contains("--orchestrator.default-data=" + new SystemHost().home().resolve(".jagt/data"));
  }

  @Test
  void launchesCopyOnItsOwnFolderAndTmuxServerAndConfigFile() {
    SystemHost host = new SystemHost();
    String[] launched =
        OrchestratorApplication.withConfigFile(
            new String[] {"--orchestrator.root=/opt/jagt", "--orchestrator.instance=t1"}, host);

    assertThat(launched)
        .contains(
            "--orchestrator.instance=t1",
            "--orchestrator.default-socket=jagt-t1",
            "--orchestrator.default-data=" + host.home().resolve(".jagt/instances/t1/data"),
            "--orchestrator.config-file=" + host.home().resolve(".jagt/instances/t1/jagt.yml"));
  }

  @Test
  void launchesTheLiveInstanceOnTmuxsDefaultServer() {
    String[] launched =
        OrchestratorApplication.withConfigFile(
            new String[] {"--orchestrator.root=/opt/jagt"}, new SystemHost());

    assertThat(launched).contains("--orchestrator.instance=live", "--orchestrator.default-socket=");
  }

  @Test
  void namesTheInstanceOnceSoSpringDoesNotJoinItWithItself() {
    String[] launched =
        OrchestratorApplication.withConfigFile(
            new String[] {"--orchestrator.root=/opt/jagt", "--orchestrator.instance=t1"},
            new SystemHost());

    assertThat(launched)
        .filteredOn(arg -> arg.startsWith("--orchestrator.instance="))
        .containsExactly("--orchestrator.instance=t1");
  }
}
