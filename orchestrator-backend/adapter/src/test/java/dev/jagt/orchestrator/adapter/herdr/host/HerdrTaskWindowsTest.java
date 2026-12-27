package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.WindowScreen.WindowState;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class HerdrTaskWindowsTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrTaskWindowsTest() throws IOException {}

  @Test
  void opensTheTaskInTabsLabelledWithItsNameRunningTheAgentLine() {
    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>(WindowState.AGENT_RUNNING));
    assertThat(world.getHerdr().getLayout().screenOf("ABC-1"))
        .contains("exec sh -c ", "agent --go");
  }

  @Test
  void replacesTheWindowOfTheSameNameInsteadOfAddingMore() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    assertThat(world.getHerdr().requests().stream().filter(r -> "tab.close".equals(r.method())))
        .hasSize(1);
    assertThat(world.getTaskWindows().killTaskWindows("jagt", "ABC-1")).isEqualTo(1);
  }

  @Test
  void restartedTaskStaysInFrontWhereTheHumanWasLookingAtItsOldTab() {
    world.getHerdr().getLayout().withTab("ABC-1", true).withTab("ABC-2", false).focusing("ABC-2");

    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-2", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    assertThat(world.getHerdr().getLayout().focusedLabel()).isEqualTo("ABC-2");
  }

  @Test
  void restartedTaskLeavesTheHumansTabInFrontWhereTheHumanWorksInAnother() {
    world.getHerdr().getLayout().withTab("ABC-1", true).withTab("ABC-2", false).focusing("ABC-1");

    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-2", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    assertThat(world.getHerdr().getLayout().focusedLabel()).isEqualTo("ABC-1");
    assertThat(world.getHerdr().requests()).noneMatch(r -> "tab.focus".equals(r.method()));
  }

  @Test
  void revivesByReEnteringTheSessionWithItsReviveCommand() {
    world.getTaskWindows().reviveTaskWindow("jagt", "agents", "ABC-1", null, Path.of("/tmp"));

    assertThat(world.getHerdr().getLayout().screenOf("ABC-1")).contains("agent --continue");
  }

  @Test
  void carriesTheAliasOnThePaneNotOnTheWindowName() {
    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", "login", Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    assertThat(world.getHerdr().requests())
        .anyMatch(r ->
            "pane.rename".equals(r.method())
                && "login".equals(r.params().path("label").asString("")));
  }

  @Test
  void renamesTabWithTaskIdAndAliasWhenAliasIsProvided() {
    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-42", "p3", Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    assertThat(world.getHerdr().requests())
        .anyMatch(r ->
            "tab.rename".equals(r.method())
                && r.params().path("tab_id").asString("").startsWith("w")
                && "ABC-42 (p3)".equals(r.params().path("label").asString("")));
  }

  @Test
  void readsWindowNameAsTaskIdFromTabLabelWithAlias() {
    world.getHerdr().getLayout().withTab("ABC-42 (p3)", true);

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-42"))
        .isEqualTo(new Reading.Read<>(WindowState.AGENT_RUNNING));
    assertThat(world.getReads().windows("jagt"))
        .extracting(HerdrReads.Window::name)
        .contains("ABC-42")
        .doesNotContain("ABC-42 (p3)");
  }

  @Test
  void opensCommandWindowsRunningTheQuotedCommandWithoutFocusingThem() {
    world
        .getCommandWindows()
        .openCommandWindow("jagt", "agents", "login", List.of("/bin/echo", "it's"));

    assertThat(world.getHerdr().getLayout().screenOf("login"))
        .contains("exec sh -c ", "/bin/echo", "it");
    assertThat(world.getHerdr().requests()).noneMatch(r -> "tab.focus".equals(r.method()));
  }

  @Test
  void opensShellWindowsRunningTheLineWithoutFocusingThem() {
    world
        .getCommandWindows()
        .openShellWindow("jagt", "agents", "build", Path.of("/tmp"), "make all");

    assertThat(world.getHerdr().getLayout().screenOf("build")).contains("make all");
    assertThat(world.getHerdr().requests()).noneMatch(r -> "tab.focus".equals(r.method()));
    verify(world.getTerminal()).openViewer(any(), eq("agents"), any());
  }
}
