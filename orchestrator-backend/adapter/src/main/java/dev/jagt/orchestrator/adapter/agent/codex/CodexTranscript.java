package dev.jagt.orchestrator.adapter.agent.codex;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.Optional;

/** Codex's rollout is the log jagt can find; it dates no activity of its own. */
final class CodexTranscript implements AgentTranscript {

  @Override
  public Optional<Path> sessionLogOf(Path worktree) {
    return CodexRollouts.newest(CodexHome.of(worktree));
  }

  /**
   * Answering nothing degrades to the signs jagt can take itself; a guess would be read as
   * certainty.
   */
  @Override
  public Reading<Long> lastSessionActivity(Path worktree) {
    return new Reading.Gone<>();
  }
}
