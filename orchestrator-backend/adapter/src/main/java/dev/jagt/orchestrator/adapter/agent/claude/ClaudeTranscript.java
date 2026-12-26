package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.adapter.agent.ClaudeContext;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/** What the record of a Claude session holds. */
@RequiredArgsConstructor
final class ClaudeTranscript implements AgentTranscript {

  private final ClaudeContext context;

  @Override
  public Reading<Path> sessionLogOf(Path worktree) {
    return ClaudeTranscripts.newestLog(ClaudeTranscripts.projectsDir(context.host()), worktree);
  }

  @Override
  public Reading<List<String>> humanSaid(Path worktree, Set<String> typedByJagt) {
    return ClaudeTranscripts.humanSaid(
        ClaudeTranscripts.projectsDir(context.host()),
        worktree,
        context.withBriefLines(typedByJagt));
  }

  @Override
  public Reading<Boolean> humanExchangeOpen(Path worktree, Set<String> typedByJagt) {
    return ClaudeTranscripts.humanExchangeOpen(
        ClaudeTranscripts.projectsDir(context.host()),
        worktree,
        context.withBriefLines(typedByJagt));
  }

  @Override
  public boolean readsWhatTheHumanTyped() {
    return true;
  }

  /**
   * The prompt cache lifetime, documented at
   * https://code.claude.com/docs/en/prompt-caching#cache-lifetime.
   */
  @Override
  public boolean cacheExpires(Duration cacheLifetime) {
    return !cacheLifetime.isZero();
  }

  @Override
  public boolean pastCacheLifetime(long lastActiveMillis, Duration cacheLifetime) {
    return cacheExpires(cacheLifetime)
        && context.clock().millis() - lastActiveMillis > cacheLifetime.toMillis();
  }

  @Override
  public Reading<Long> lastSessionActivity(Path worktree) {
    return ClaudeTranscripts.lastEntryMillis(
        ClaudeTranscripts.projectsDir(context.host()), worktree);
  }

  @Override
  public Reading<Long> lastContextTokens(Path worktree) {
    return sessionLogOf(worktree).then(LastCallContext::of);
  }

  @Override
  public Reading<Long> contextTokensOf(Path sessionLog) {
    return LastCallContext.of(sessionLog);
  }

  @Override
  public Reading<String> conversationTail(Path worktree, int maxChars, Set<String> typedByJagt) {
    return ClaudeTranscripts.tail(
        ClaudeTranscripts.projectsDir(context.host()),
        worktree,
        maxChars,
        context.withBriefLines(typedByJagt));
  }
}
