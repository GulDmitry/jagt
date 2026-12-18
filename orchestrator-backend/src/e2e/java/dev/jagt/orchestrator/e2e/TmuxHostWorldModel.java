package dev.jagt.orchestrator.e2e;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.terminal.AgentWindowCommands;
import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.adapter.tmux.TmuxReads;
import dev.jagt.orchestrator.adapter.tmux.host.TmuxOpening;
import dev.jagt.orchestrator.adapter.tmux.host.TmuxSessions;
import dev.jagt.orchestrator.adapter.tmux.host.TmuxTaskWindows;
import dev.jagt.orchestrator.adapter.tmux.host.TmuxWindowScreen;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.CliDrivers;
import java.nio.file.Path;
import java.util.List;
import lombok.Getter;

@Getter
public final class TmuxHostWorldModel {

  private final TaskWindows taskWindows;
  private final WindowScreen screen;

  TmuxHostWorldModel(Path root, Processes processes, AgentLaunch agentRuntime) {
    TmuxSessions sessions =
        new TmuxSessions(
            processes,
            new TmuxReads(processes, new TmuxProperties("tmux", "")),
            new SessionEnvironmentWorldModel(root).getEnvironment(),
            mock(TerminalDriver.class));
    taskWindows =
        new TmuxTaskWindows(
            sessions,
            new TmuxOpening(sessions),
            new AgentWindowCommands(agentRuntime, new CliDrivers(List.of())));
    screen = new TmuxWindowScreen(sessions);
  }
}
