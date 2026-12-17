package dev.jagt.orchestrator.adapter.replay;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;

/** A window that idles while {@link ReplaySessions} plays the recorded moves. */
@RequiredArgsConstructor
final class ReplayLaunch implements AgentLaunch {

  private final ReplaySessions sessions;

  @Override
  public String launchCommand(Path worktree, LaunchMode mode) {
    sessions.launched(worktree);
    return "exec cat >/dev/null";
  }
}
