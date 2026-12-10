package dev.jagt.orchestrator.e2e;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.tmux.TmuxOpening;
import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.adapter.tmux.TmuxReads;
import dev.jagt.orchestrator.adapter.tmux.TmuxSessions;
import dev.jagt.orchestrator.adapter.tmux.TmuxTaskWindows;
import dev.jagt.orchestrator.adapter.tmux.TmuxWindowScreen;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import java.nio.file.Path;
import lombok.Getter;

@Getter
public final class FakeTmuxHostWorld {

  private final TaskWindows taskWindows;
  private final WindowScreen screen;

  FakeTmuxHostWorld(Path root, Processes processes, AgentLaunch agentRuntime) {
    TmuxSessions sessions =
        new TmuxSessions(
            processes,
            new TmuxReads(processes, new TmuxProperties("tmux", "")),
            new FakeSessionEnvironmentWorld(root).getEnvironment(),
            mock(TerminalDriver.class));
    taskWindows = new TmuxTaskWindows(sessions, new TmuxOpening(sessions), agentRuntime);
    screen = new TmuxWindowScreen(sessions);
  }
}
