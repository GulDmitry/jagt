package dev.jagt.orchestrator.adapter.agent;

import static dev.jagt.orchestrator.adapter.agent.WorktreeWiring.shellQuote;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;

/** A session that runs the configured script on the worktree, or ends at once without one. */
@RequiredArgsConstructor
final class StubLaunch implements AgentLaunch {

  private final StubAgentProperties stub;

  @Override
  public String launchCommand(Path worktree, LaunchMode mode) {
    if (stub.script() == null) {
      // Exits immediately and successfully: a hanging placeholder would wait out its own timeout.
      return "true";
    }
    return shellQuote(stub.script())
        + " "
        + shellQuote(worktree.toString())
        + (mode == LaunchMode.PLAN ? " plan" : "");
  }
}
