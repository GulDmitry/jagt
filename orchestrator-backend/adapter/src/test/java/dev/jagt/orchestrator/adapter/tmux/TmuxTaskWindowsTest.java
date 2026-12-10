package dev.jagt.orchestrator.adapter.tmux;

import static dev.jagt.orchestrator.adapter.tmux.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.terminal.SessionEnvironment;
import dev.jagt.orchestrator.adapter.worktree.DockerComposeContainers;
import dev.jagt.orchestrator.adapter.worktree.NoWorktreeContainers;
import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TmuxTaskWindowsTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final AgentLaunch agent = mock(AgentLaunch.class);
  private final StateService state = mock(StateService.class);
  private final FakeProcesses processes =
      new FakeProcesses().answering(new Processes.Result(0, "@9", ""));
  private final TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
  private final TmuxTaskWindows windows =
      new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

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
  void launchesTheAgentWithoutModelFlagWhereNoModelIsAsked() {
    when(agent.launchCommand(Path.of("/wt/ABC-1"), LaunchMode.WORK)).thenReturn("agent-cmd");

    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(command -> {
          assertThat(command).containsSequence("new-window", "-d", "-P");
          assertThat(command.getLast()).contains("agent-cmd").endsWith("; exec sleep 15");
        });
  }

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
  void restoresWhatTheAgentWasProvisionedWithBeforeOpeningItsWindow() {
    doAnswer(
            _ -> {
              assertThat(processes.issuedContaining("new-window")).isEmpty();
              return null;
            })
        .when(agent)
        .beforeLaunch(Path.of("/wt/ABC-1"));

    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

    verify(agent).beforeLaunch(Path.of("/wt/ABC-1"));
    assertThat(processes.issuedContaining("new-window")).hasSize(1);
  }

  @Test
  void launchesTheAgentOnTheModelAskedFor() {
    when(agent.launchCommand(Path.of("/wt/ABC-1"), LaunchMode.PLAN, "opus"))
        .thenReturn("agent-on-opus");

    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.PLAN, "opus");

    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(command -> assertThat(command.getLast()).contains("agent-on-opus"));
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

  @Test
  void revivesTheTaskInWindowRunningTheRuntimesReviveCommand() {
    when(agent.reviveCommand(Path.of("/wt/ABC-1"))).thenReturn("agent --continue");

    windows.reviveTaskWindow("jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"));

    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(command -> {
          assertThat(command).containsSequence("new-window", "-d", "-P");
          assertThat(command.getLast()).contains("agent --continue");
        });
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

  @Test
  void startsTaskSessionUnderItsOwnComposeProject() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "@9", ""));
    TmuxSessions sessions =
        new TmuxSessions(
            processes,
            new TmuxReads(processes, new TmuxProperties("", "")),
            new SessionEnvironment(
                new OrchestratorPaths(OrchestratorProperties.defaults(), FakeHost.machine()),
                new DockerComposeContainers(processes),
                FakeHost.machine(),
                state),
            terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    windows.openTaskWindow(
        "jagt",
        "agents",
        "ABC-1",
        null,
        Path.of("/data/tasks/ABC-1/worktrees/Shop"),
        LaunchMode.WORK,
        "");

    assertThat(processes.issuedContaining("new-window"))
        .singleElement()
        .satisfies(command ->
            assertThat(command.getLast()).startsWith("COMPOSE_PROJECT_NAME='shop-abc-1' "));
  }

  @Test
  void stopsGitClimbingOutOfScratchFolderWhereTheSessionRuns() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "@9", ""));
    TmuxProperties properties = new TmuxProperties("", "");
    OrchestratorPaths paths =
        new OrchestratorPaths(OrchestratorProperties.defaults(), FakeHost.machine());
    TmuxSessions sessions =
        new TmuxSessions(
            processes,
            new TmuxReads(processes, properties),
            new SessionEnvironment(paths, new NoWorktreeContainers(), FakeHost.machine(), state),
            terminal);
    TmuxTaskWindows windows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, paths.scratch("ABC-1"), LaunchMode.PLAN, "");

    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(command ->
            assertThat(command.getLast())
                .startsWith("GIT_CEILING_DIRECTORIES='" + paths.layout().tasks() + "' "));
  }

  @Test
  void leavesGitsCeilingAloneForWorktreeOfRepository() {
    windows.openTaskWindow(
        "jagt", "agents", "ABC-1", null, Path.of("/wt/ABC-1"), LaunchMode.WORK, "");

    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .noneSatisfy(command -> assertThat(command.getLast()).contains("GIT_CEILING_DIRECTORIES"));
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
