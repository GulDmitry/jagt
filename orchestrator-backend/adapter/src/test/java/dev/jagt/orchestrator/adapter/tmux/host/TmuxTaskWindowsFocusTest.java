package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.StateService;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class TmuxTaskWindowsFocusTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final AgentLaunch agent = mock(AgentLaunch.class);
  private final StateService state = mock(StateService.class);

  @Test
  void refusesToFocusWindowTheTaskDoesNotHave() {
    FakeProcesses processes =
        new FakeProcesses()
            .answering(new Processes.Result(1, "", "no server running on /tmp/tmux-501/default"));
    TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    assertThat(windows.focusTaskWindow("jagt", "agents", "ABC-1")).isFalse();
    verify(terminal, never()).openViewer(any(), any(), any());
  }

  @Test
  void selectsTheTasksWindowAndOpensTheViewerWhereNoClientIsAttached() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""));
    processes.answering(
        new Processes.Result(0, "@1 100 1700000000 XABC-1\n@2 200 1700000500 ABC-1\n", ""),
        "list-windows");
    TmuxProperties properties = new TmuxProperties("/opt/jagt/tmux", "");
    TmuxSessions sessions = tmuxSessions().withTmux(properties).build(state, processes, terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    boolean focused = windows.focusTaskWindow("jagt", "agents", "ABC-1");

    assertThat(focused).isTrue();
    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(command ->
            assertThat(command).startsWith("/opt/jagt/tmux", "select-window", "-t", "@2"));
    verify(terminal)
        .openViewer(eq(List.of("/opt/jagt/tmux", "attach", "-t", "jagt")), eq("agents"), any());
  }

  @Test
  void opensNoSecondViewerWhereClientIsAlreadyAttached() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""));
    processes.answering(new Processes.Result(0, "@2 200 1700000500 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(0, "0", ""), "list-clients");
    TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    windows.focusTaskWindow("jagt", "agents", "ABC-1");

    verify(terminal, never()).openViewer(any(), any(), any());
  }

  @Test
  void opensViewerWhereOnlyControlClientIsAttached() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""));
    processes.answering(new Processes.Result(0, "@2 200 1700000500 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(0, "1", ""), "list-clients");
    TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    windows.focusTaskWindow("jagt", "agents", "ABC-1");

    verify(terminal).openViewer(any(), any(), any());
  }

  @Test
  void opensTheViewerWhereTaskWindowIsOpenedAndNoClientIsAttached() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "@9", ""));
    processes.answering(new Processes.Result(0, "", ""), "list-clients");
    TmuxProperties properties = new TmuxProperties("/opt/jagt/tmux", "");
    TmuxSessions sessions = tmuxSessions().withTmux(properties).build(state, processes, terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

    verify(terminal)
        .openViewer(eq(List.of("/opt/jagt/tmux", "attach", "-t", "jagt")), eq("agents"), any());
  }
}
