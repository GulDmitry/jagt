package dev.jagt.orchestrator.adapter.agent.role;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** A scripted session nobody types into, so the human said nothing. */
public final class ScriptedTranscript implements AgentTranscript {

  @Override
  public Optional<List<String>> humanSaid(Path worktree, Set<String> typedByJagt) {
    return Optional.of(List.of());
  }

  @Override
  public boolean readsWhatTheHumanTyped() {
    return true;
  }

  @Override
  public Reading<Long> lastSessionActivity(Path worktree) {
    return new Reading.Gone<>();
  }
}
