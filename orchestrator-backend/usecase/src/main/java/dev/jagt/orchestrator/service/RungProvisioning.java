package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.Rung;
import java.nio.file.Path;
import java.util.List;

/**
 * Writes into the session's worktree, the first, what the CLI a rung names needs, before a session
 * starts on it; it may write in every worktree of the task.
 */
@FunctionalInterface
public interface RungProvisioning {

  void provide(Rung rung, List<Path> worktrees);
}
