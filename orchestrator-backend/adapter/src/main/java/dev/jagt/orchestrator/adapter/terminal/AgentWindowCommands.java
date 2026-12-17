package dev.jagt.orchestrator.adapter.terminal;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The command line a task window runs for the agent, new or revived, and the setup before it. */
@Component
@RequiredArgsConstructor
public final class AgentWindowCommands {

  private final AgentLaunch agentRuntime;

  public String open(Path worktreePath, LaunchMode mode, String model) {
    return model.isBlank()
        ? agentRuntime.launchCommand(worktreePath, mode)
        : agentRuntime.launchCommand(worktreePath, mode, model);
  }

  public String revive(Path worktreePath) {
    return agentRuntime.reviveCommand(worktreePath);
  }

  public void prepare(Path worktreePath) {
    agentRuntime.beforeLaunch(worktreePath);
  }
}
