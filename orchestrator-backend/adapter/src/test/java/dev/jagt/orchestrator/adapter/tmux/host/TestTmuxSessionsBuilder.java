package dev.jagt.orchestrator.adapter.tmux.host;

import dev.jagt.orchestrator.adapter.terminal.AgentWindowCommands;
import dev.jagt.orchestrator.adapter.terminal.SessionEnvironment;
import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.adapter.tmux.TmuxReads;
import dev.jagt.orchestrator.adapter.worktree.NoWorktreeContainers;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.CliDrivers;
import dev.jagt.orchestrator.testing.FakeHost;
import java.util.List;
import lombok.With;

@With
public record TestTmuxSessionsBuilder(TmuxProperties tmux) {

  public static TestTmuxSessionsBuilder tmuxSessions() {
    return new TestTmuxSessionsBuilder(new TmuxProperties("", ""));
  }

  public TmuxSessions build(StateService state, Processes processes, TerminalDriver terminal) {
    return new TmuxSessions(
        processes,
        new TmuxReads(processes, tmux),
        new SessionEnvironment(
            new OrchestratorPaths(OrchestratorProperties.defaults(), FakeHost.machine()),
            new NoWorktreeContainers(),
            FakeHost.machine(),
            state),
        terminal);
  }

  public TmuxSessions build(
      StateService state, Processes processes, TmuxReads reads, TerminalDriver terminal) {
    return new TmuxSessions(
        processes,
        reads,
        new SessionEnvironment(
            new OrchestratorPaths(OrchestratorProperties.defaults(), FakeHost.machine()),
            new NoWorktreeContainers(),
            FakeHost.machine(),
            state),
        terminal);
  }

  public TmuxTaskWindows taskWindows(TmuxSessions sessions, AgentLaunch agent) {
    return new TmuxTaskWindows(
        sessions,
        new TmuxOpening(sessions),
        new AgentWindowCommands(agent, new CliDrivers(List.of())));
  }
}
