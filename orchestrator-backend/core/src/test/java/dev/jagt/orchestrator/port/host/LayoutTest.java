package dev.jagt.orchestrator.port.host;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LayoutTest {

  @Test
  void keepsJagtsOwnStateInItsFolderAndTheRestUnderTheDataFolder() {
    Layout layout = new Layout(Path.of("/d"), null);

    assertThat(layout.stateFile()).isEqualTo(Path.of("/d/jagt/state.json"));
    assertThat(layout.archive()).isEqualTo(Path.of("/d/archive"));
    assertThat(layout.memory()).isEqualTo(Path.of("/d/memory"));
    assertThat(layout.logs()).isEqualTo(Path.of("/d/logs"));
  }

  @Test
  void cutsOneCheckoutOfRoleBranchPerProjectUnderTheDataFolder() {
    Layout layout = new Layout(Path.of("/d"), null);

    assertThat(layout.roleBranchWorktree("web", "jagt/acceptance-qa"))
        .isEqualTo(Path.of("/d/role-branches/web-jagt-acceptance-qa"));
  }

  @Test
  void keepsTheConfiguredStateFileWhereItWasPut() {
    Layout layout = new Layout(Path.of("/d"), Path.of("/s/own.json"));

    assertThat(layout.stateFile()).isEqualTo(Path.of("/s/own.json"));
    assertThat(layout.tasks()).isEqualTo(Path.of("/d/tasks"));
  }

  @Test
  void clonesProjectsUnderTheDataFolder() {
    Layout layout = new Layout(Path.of("/d"), Path.of("/s/own.json"));

    assertThat(layout.clone("web")).isEqualTo(Path.of("/d/projects/web"));
  }

  @Test
  void createsEveryFolderOfTheTreeAtStart() {
    Layout layout = new Layout(Path.of("/d"), null);

    assertThat(layout.folders())
        .containsExactly(
            Path.of("/d/jagt"),
            Path.of("/d/projects"),
            Path.of("/d/tasks"),
            Path.of("/d/archive"),
            Path.of("/d/records"),
            Path.of("/d/memory"),
            Path.of("/d/logs"));
  }
}
