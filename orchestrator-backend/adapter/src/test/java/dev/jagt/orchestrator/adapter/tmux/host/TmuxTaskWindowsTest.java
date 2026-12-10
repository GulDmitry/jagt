package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TmuxTaskWindowsTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final AgentLaunch agent = mock(AgentLaunch.class);
  private final StateService state = mock(StateService.class);
  private final FakeProcesses processes =
      new FakeProcesses().answering(new Processes.Result(0, "@9", ""));
  private final TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
  private final TmuxTaskWindows windows =
      new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

  @Test
  void opensTheTasksWindowWithoutSelectingItWhereTheHumanWorksInAnother() {
    when(agent.launchCommand(Path.of("/wt/ABC-2"), LaunchMode.WORK)).thenReturn("agent-cmd");
    processes.answering(
        new Processes.Result(0, "1 ABC-1\n0 ABC-2\n", ""),
        "list-windows",
        "#{window_active} #{window_name}");

    windows.openTaskWindow(
        "jagt", "agents", "ABC-2", null, Path.of("/wt/ABC-2"), LaunchMode.WORK, "");

    assertThat(processes.issuedContaining("new-window"))
        .singleElement()
        .satisfies(command -> assertThat(command).contains("-d"));
    assertThat(processes.issuedContaining("select-window")).isEmpty();
  }

  @Test
  void restartedTaskStaysInFrontWhereTheHumanWasLookingAtItsOldWindow() {
    when(agent.launchCommand(Path.of("/wt/ABC-2"), LaunchMode.WORK)).thenReturn("agent-cmd");
    processes.answering(
        new Processes.Result(0, "0 ABC-1\n1 ABC-2\n", ""),
        "list-windows",
        "#{window_active} #{window_name}");

    windows.openTaskWindow(
        "jagt", "agents", "ABC-2", null, Path.of("/wt/ABC-2"), LaunchMode.WORK, "");

    assertThat(processes.issuedContaining("select-window"))
        .singleElement()
        .satisfies(command -> assertThat(command).endsWith("select-window", "-t", "@9"));
  }

  @Test
  void carriesTheAliasInWindowOptionAndLeavesTheWindowNameTheTask() {
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", "login fix", Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(command ->
            assertThat(command)
                .containsSequence("set-option", "-w", "-t", "@9", "@jagt_alias", "login fix"));
    assertThat(commands).anySatisfy(command -> assertThat(command).containsSequence("-n", "ABC-1"));
  }

  @Test
  void setsNoAliasOptionOnWindowWhoseTaskHasNone() {
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", "  ", Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

    List<List<String>> commands = processes.issued();
    assertThat(commands).noneMatch(command -> command.contains("@jagt_alias"));
  }

  @Test
  void createsTheSessionWhereNoneExistsYet() {
    processes.answering(new Processes.Result(1, "", "no session"), "has-session");

    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(
            command -> assertThat(command).containsSequence("new-session", "-d", "-s", "jagt"));
  }

  @Test
  void createsNoSessionWhereOneExists() {
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

    List<List<String>> commands = processes.issued();
    assertThat(commands).noneMatch(command -> command.contains("new-session"));
  }

  @Test
  void killsTheTasksEarlierWindowBeforeOpeningItsNewOne() {
    processes.answering(new Processes.Result(0, "@4 ABC-1\n", ""), "list-windows");

    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(command -> assertThat(command).containsSequence("kill-window", "-t", "@4"));
  }

  @ParameterizedTest
  @CsvSource({
    "automatic-rename,no such window,tmux window rename failed",
    "escape-time,unknown option,tmux session options failed"
  })
  void warnsWhereTmuxStepOfOpeningTheWindowFailed(String step, String error, String event) {
    processes.answering(new Processes.Result(1, "", error), step);
    try (FakeLogCapture log = new FakeLogCapture(TmuxOpening.class)) {
      windows.openTaskWindow(
          "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

      assertThat(log.events())
          .filteredOn(logged -> event.equals(logged.getMessage()))
          .extracting(ILoggingEvent::getLevel)
          .containsExactly(Level.WARN);
    }
  }

  @Test
  void opensNoTaskWindowWhereTheSessionsWindowsCannotBeListed() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""));
    processes.answering(new Processes.Result(1, "", "server timed out"), "list-windows");
    TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    assertThatThrownBy(() ->
            windows.openTaskWindow(
                "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.WORK, ""))
        .isInstanceOf(IllegalStateException.class);
    assertThat(processes.issuedContaining("new-window")).isEmpty();
  }

  @Nested
  class OnConfiguredSocket {

    private final FakeProcesses socketProcesses =
        new FakeProcesses().answering(new Processes.Result(0, "", ""));
    private TmuxTaskWindows socketWindows;

    @BeforeEach
    void setUp() {
      socketProcesses.answering(
          new Processes.Result(0, "@2 200 1700000500 ABC-1\n", ""), "list-windows");
      TmuxProperties properties = new TmuxProperties("/opt/jagt/tmux", "jagt-sock");
      TmuxSessions sessions =
          tmuxSessions().withTmux(properties).build(state, socketProcesses, terminal);
      socketWindows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);
    }

    @Test
    void everyTmuxCommandNamesTheServer() {
      socketWindows.focusTaskWindow("jagt", "agents", "ABC-1");

      assertThat(socketProcesses.issued())
          .isNotEmpty()
          .allSatisfy(
              command -> assertThat(command).startsWith("/opt/jagt/tmux", "-L", "jagt-sock"));
    }

    @Test
    void theViewerAttachesToTheSession() {
      socketWindows.focusTaskWindow("jagt", "agents", "ABC-1");

      verify(terminal)
          .openViewer(
              eq(List.of("/opt/jagt/tmux", "-L", "jagt-sock", "attach", "-t", "jagt")),
              eq("agents"),
              any());
    }
  }
}
