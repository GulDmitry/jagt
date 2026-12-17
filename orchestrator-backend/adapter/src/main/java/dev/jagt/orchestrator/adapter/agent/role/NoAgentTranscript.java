package dev.jagt.orchestrator.adapter.agent.role;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import java.nio.file.Path;
import java.util.OptionalLong;

/** A CLI whose record jagt cannot read has none to find, quote or date. */
public final class NoAgentTranscript implements AgentTranscript {

  @Override
  public OptionalLong lastSessionActivity(Path worktree) {
    return OptionalLong.empty();
  }
}
