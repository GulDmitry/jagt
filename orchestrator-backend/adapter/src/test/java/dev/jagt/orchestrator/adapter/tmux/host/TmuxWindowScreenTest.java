package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.port.terminal.WindowScreen.WindowState;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.observe.Reading;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TmuxWindowScreenTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final StateService state = mock(StateService.class);

  @ParameterizedTest
  @CsvSource({"0, 4242, AGENT_RUNNING", "0, '', DEAD_SHELL", "1, '', DEAD_SHELL"})
  void tellsWindowWhoseAgentRunsFromOneLeftWithItsShell(
      int pgrepExit, String children, WindowState expected) {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(0, "@1 100 1700000000 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(pgrepExit, children, ""), "pgrep");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.taskWindowState("jagt", "ABC-1")).isEqualTo(new Reading.Read<>(expected));
  }

  @Test
  void reportsMissingWindowWhereTheSessionListsNone() {
    FakeProcesses processes =
        new FakeProcesses()
            .answering(new Processes.Result(1, "", "no server running on /tmp/tmux-501/default"));
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.taskWindowState("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
    assertThat(screen.lastWindowActivityMillis("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void readsTheLastOutputOfTheTasksOwnWindowNotOfOneWhoseNameEndsTheSame() {
    FakeProcesses processes =
        new FakeProcesses()
            .answering(
                new Processes.Result(0, "@1 100 1700000000 XABC-1\n@2 200 1700000500 ABC-1\n", ""));
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.lastWindowActivityMillis("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>(1_700_000_500_000L));
  }

  @Test
  void returnsTheScreenOfTheTasksWindow() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(0, "@2 200 1700000500 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(0, "$ build ok", ""), "capture-pane");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.screenOf("jagt", "ABC-1")).isEqualTo(new Reading.Read<>("$ build ok"));
  }

  @Test
  void readsTheLastLinesAnAgentPrintedBeforeItExited() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(0, "@1 100 1700000000 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(1, "", ""), "pgrep");
    processes.answering(
        new Processes.Result(
            0,
            """
            Welcome
            Loading servers
            Error: Invalid MCP configuration:
              mcpServers.jagt: missing command

            [jagt] agent exited — window closes in 15s (Ctrl+C to close now)

            """,
            ""),
        "capture-pane");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.exitTail("jagt", "ABC-1"))
        .isEqualTo(
            new Reading.Read<>(
                """
                Loading servers
                Error: Invalid MCP configuration:
                  mcpServers.jagt: missing command\
                """));
  }

  @Test
  void readsNoExitWhileTheAgentRuns() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(0, "@1 100 1700000000 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(0, "4242\n", ""), "pgrep");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.exitTail("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void reportsNoScreenForTaskWithoutWindow() {
    FakeProcesses processes =
        new FakeProcesses()
            .answering(new Processes.Result(1, "", "no server running on /tmp/tmux-501/default"));
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.screenOf("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void readsAnEmptyTailWhereTheAgentExitedPrintingNothing() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(0, "@1 100 1700000000 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(1, "", ""), "pgrep");
    processes.answering(
        new Processes.Result(
            0, "[jagt] agent exited — window closes in 15s (Ctrl+C to close now)\n", ""),
        "capture-pane");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.exitTail("jagt", "ABC-1")).isEqualTo(new Reading.Read<>(""));
  }
}
