package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.StateService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TmuxTaskWindowsNamingTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final AgentLaunch agent = mock(AgentLaunch.class);
  private final StateService state = mock(StateService.class);

  @ParameterizedTest
  @ValueSource(strings = {"jagt:agents", "jagt.agents"})
  void refusesSessionNameTmuxWouldReadAsWindowOrPane(String name) {
    assertThat(TmuxTaskWindows.reserved(name)).contains("contains ':' or '.', which tmux reserves");
  }

  @Test
  void acceptsSessionNameCarryingNeitherReservedCharacter() {
    assertThat(TmuxTaskWindows.reserved("agents")).isEmpty();
  }

  @Test
  void namesTheSessionJagtWhereNoneIsConfigured() {
    TmuxSessions sessions = tmuxSessions().build(state, mock(Processes.class), terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    assertThat(windows.sessionName(null)).isEqualTo("jagt");
    assertThat(windows.sessionName("  ")).isEqualTo("jagt");
    assertThat(windows.sessionName("work")).isEqualTo("work");
  }

  @Test
  void refusesThroughTheHostSessionNameTmuxReserves() {
    TmuxSessions sessions = tmuxSessions().build(state, mock(Processes.class), terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    assertThat(windows.unaddressable("a:b")).isPresent();
    assertThat(windows.unaddressable("ab")).isEmpty();
  }

  @Test
  void killsEveryWindowOfTheTaskAndCountsTheOnesThatWentAway() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(
        new Processes.Result(0, "@1 XABC-1\n@2 ABC-1\n@3 ABC-1\n@4 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(0, "", ""), "kill-window", "@2");
    processes.answering(new Processes.Result(0, "", ""), "kill-window", "@3");
    processes.answering(new Processes.Result(1, "", "gone"), "kill-window", "@4");
    TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    int killed = windows.killTaskWindows("jagt", "ABC-1");

    assertThat(killed).isEqualTo(2);
    List<List<String>> commands = processes.issued();
    assertThat(commands).noneMatch(command -> command.contains("@1"));
  }

  @Test
  void killsNothingWhereTheSessionListsNoWindow() {
    FakeProcesses processes =
        new FakeProcesses()
            .answering(new Processes.Result(1, "", "no server running on /tmp/tmux-501/default"));
    TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    assertThat(windows.killTaskWindows("jagt", "ABC-1")).isZero();
  }
}
