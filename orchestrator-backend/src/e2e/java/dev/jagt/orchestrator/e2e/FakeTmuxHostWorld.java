package dev.jagt.orchestrator.e2e;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.adapter.tmux.TmuxReads;
import dev.jagt.orchestrator.adapter.tmux.TmuxSessionHost;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.SessionHost;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import java.nio.file.Path;
import lombok.Getter;

@Getter
public final class FakeTmuxHostWorld {

  private final SessionHost host;

  FakeTmuxHostWorld(Path root, Processes processes, AgentLaunch agentRuntime) {
    host =
        new TmuxSessionHost(
            processes,
            new TmuxReads(processes, new TmuxProperties("tmux", "")),
            new FakeSessionEnvironmentWorld(root).getEnvironment(),
            mock(TerminalDriver.class),
            agentRuntime);
  }
}
