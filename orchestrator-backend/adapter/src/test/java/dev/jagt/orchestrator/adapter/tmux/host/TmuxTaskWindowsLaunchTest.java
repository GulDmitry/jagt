package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.terminal.SessionEnvironment;
import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.adapter.tmux.TmuxReads;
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
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class TmuxTaskWindowsLaunchTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final AgentLaunch agent = mock(AgentLaunch.class);
  private final StateService state = mock(StateService.class);
  private final FakeProcesses processes =
      new FakeProcesses().answering(new Processes.Result(0, "@9", ""));
  private final TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
  private final TmuxTaskWindows windows =
      new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agent);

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
}
