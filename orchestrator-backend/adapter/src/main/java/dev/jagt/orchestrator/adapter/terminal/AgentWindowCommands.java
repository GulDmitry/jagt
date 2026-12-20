package dev.jagt.orchestrator.adapter.terminal;

import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.service.session.CliDrivers;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The command line a task window runs for the agent, new or revived, and the setup before it. */
@Component
@RequiredArgsConstructor
public final class AgentWindowCommands {

  private final AgentLaunch agentRuntime;
  private final CliDrivers drivers;

  /** The rung's own CLI starts the session; a blank or unknown one is the running CLI. */
  public String open(Path worktreePath, LaunchMode mode, Rung rung) {
    return drivers
        .of(rung.cli())
        .map(CliDriver::launch)
        .map(launch -> started(launch, worktreePath, mode, rung))
        .orElseGet(() -> agentRuntime.sessionCommand(worktreePath, mode, rung));
  }

  private static String started(AgentLaunch launch, Path worktreePath, LaunchMode mode, Rung rung) {
    launch.beforeLaunch(worktreePath);
    return launch.sessionCommand(worktreePath, mode, rung);
  }

  public String revive(Path worktreePath) {
    return agentRuntime.reviveCommand(worktreePath);
  }

  public void prepare(Path worktreePath) {
    agentRuntime.beforeLaunch(worktreePath);
  }
}
