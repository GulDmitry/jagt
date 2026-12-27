package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.host.Processes;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class HerdrViewerTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrViewerTest() throws IOException {}

  @Test
  void opensTheViewerWhereNoClientOfTheSessionRuns() {
    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    verify(world.getTerminal())
        .openViewer(
            eq(
                List.of(
                    "env",
                    "XDG_CONFIG_HOME=/state",
                    "HERDR_CONFIG_PATH=/state/herdr/jagt-config.toml",
                    "/bin/herdr",
                    "session",
                    "attach",
                    "jagt")),
            eq("agents"),
            any());
  }

  @Test
  void opensTheViewerWhereOnlyOtherSessionsHaveClients() {
    world
        .getProcesses()
        .answering(
            new Processes.Result(0, "/opt/homebrew/bin/herdr session attach other\n", ""), "ps");

    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    verify(world.getTerminal()).openViewer(any(), eq("agents"), any());
  }

  @Test
  void opensNoSecondViewerWhereClientsOfTheSessionRun() {
    world
        .getProcesses()
        .answering(
            new Processes.Result(0, "/opt/homebrew/bin/herdr session attach jagt\n", ""), "ps");

    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    verify(world.getTerminal(), never()).openViewer(any(), any(), any());
  }

  @Test
  void opensTheViewerWhereOnlyTheTerminalHoldingTheAttachCommandRuns() {
    world
        .getProcesses()
        .answering(
            new Processes.Result(
                0,
                "/Applications/kitty.app/Contents/MacOS/kitty --single-instance --listen-on"
                    + " unix:/tmp/jagt-kitty-agents -- /bin/herdr session attach jagt\n"
                    + "-zsh\n",
                ""),
            "ps");

    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    verify(world.getTerminal()).openViewer(any(), eq("agents"), any());
  }

  @Test
  void opensTheViewerWhereAnotherProgramRunsTheSameAttachWords() {
    world
        .getProcesses()
        .answering(new Processes.Result(0, "/usr/bin/other session attach jagt\n", ""), "ps");

    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    verify(world.getTerminal()).openViewer(any(), eq("agents"), any());
  }

  @Test
  void opensTheViewerWhereTheClientLineLacksTheSessionName() {
    world
        .getProcesses()
        .answering(new Processes.Result(0, "/opt/homebrew/bin/herdr session attach\n", ""), "ps");

    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    verify(world.getTerminal()).openViewer(any(), eq("agents"), any());
  }

  @Test
  void focusesTheTaskTabAndOpensTheViewer() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    boolean focused = world.getTaskWindows().focusTaskWindow("jagt", "agents", "ABC-1");

    assertThat(focused).isTrue();
    assertThat(world.getHerdr().requests()).anyMatch(r -> "tab.focus".equals(r.method()));
    verify(world.getTerminal()).openViewer(any(), eq("agents"), any());
  }

  @Test
  void focusesNothingWhereTheTaskHasNoWindow() {
    assertThat(world.getTaskWindows().focusTaskWindow("jagt", "agents", "ABC-1")).isFalse();
  }

  @Test
  void namesTheSessionJagtWhereNoneIsConfigured() {
    assertThat(world.getTaskWindows().sessionName(" ")).isEqualTo("jagt");
  }
}
