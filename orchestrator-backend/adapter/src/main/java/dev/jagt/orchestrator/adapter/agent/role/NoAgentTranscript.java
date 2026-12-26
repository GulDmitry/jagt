package dev.jagt.orchestrator.adapter.agent.role;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;

/** A CLI whose record jagt cannot read has none to find, quote or date. */
public final class NoAgentTranscript implements AgentTranscript {

  @Override
  public Reading<Long> lastSessionActivity(Path worktree) {
    return new Reading.Gone<>();
  }
}
