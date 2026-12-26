package dev.jagt.orchestrator.port.agent.role;

import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/** What the record of a session of this CLI holds. */
@FunctionalInterface
public interface AgentTranscript {

  /**
   * The log a session in {@code worktree} is appending to; gone where this runtime keeps none jagt
   * can find, unreadable where the search failed.
   */
  default Reading<Path> sessionLogOf(Path worktree) {
    return new Reading.Gone<>();
  }

  /**
   * What a human typed into the session in {@code worktree}, oldest first, with this runtime's own
   * launch prompts and every {@code typedByJagt} cut out. Unreadable where the record failed to
   * read, which is not "said nothing"; gone where this runtime keeps none to read.
   */
  default Reading<List<String>> humanSaid(Path worktree, Set<String> typedByJagt) {
    return new Reading.Gone<>();
  }

  /**
   * Whether the session's newest prompt is the human's and its answer has not ended; unreadable
   * where the record failed to read, gone where the session kept none.
   */
  default Reading<Boolean> humanExchangeOpen(Path worktree, Set<String> typedByJagt) {
    return new Reading.Gone<>();
  }

  /** Whether {@link #humanSaid} can answer at all. */
  default boolean readsWhatTheHumanTyped() {
    return false;
  }

  /**
   * Whether a conversation's cache goes cold after {@code cacheLifetime}; false where none does.
   */
  default boolean cacheExpires(Duration cacheLifetime) {
    return false;
  }

  /**
   * Whether a conversation last active at {@code lastActiveMillis} has lost its cache; false where
   * none expires.
   */
  default boolean pastCacheLifetime(long lastActiveMillis, Duration cacheLifetime) {
    return false;
  }

  /**
   * Epoch millis of the last entry in the session's own record, 0 while it holds none; gone where
   * this runtime dates no activity, unreadable where the record failed to read.
   */
  Reading<Long> lastSessionActivity(Path worktree);

  /**
   * The tokens of context the session's last model call held; gone where this runtime's record does
   * not say, unreadable where it failed to read.
   */
  default Reading<Long> lastContextTokens(Path worktree) {
    return new Reading.Gone<>();
  }

  /**
   * The tokens of context the call last logged to {@code sessionLog} held; gone where unsaid,
   * unreadable where the log failed to read.
   */
  default Reading<Long> contextTokensOf(Path sessionLog) {
    return new Reading.Gone<>();
  }

  /**
   * What the conversation in {@code worktree} last said, newest kept within {@code maxChars}: the
   * human's prompts, every {@code typedByJagt} cut out, and the model's own text, never a tool's
   * input or output. Gone where this runtime keeps no record to read or it holds no such text,
   * unreadable where the record failed to read.
   */
  default Reading<String> conversationTail(Path worktree, int maxChars, Set<String> typedByJagt) {
    return new Reading.Gone<>();
  }
}
