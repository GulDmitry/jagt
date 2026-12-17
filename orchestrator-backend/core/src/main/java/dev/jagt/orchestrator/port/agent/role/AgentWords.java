package dev.jagt.orchestrator.port.agent.role;

import java.util.Set;

/** What this CLI says and answers in its own words. */
public interface AgentWords {

  /**
   * What this CLI calls a start that follows a COMPACTION, the one start that lost the brief; blank
   * when silent.
   */
  default String compactedStart() {
    return "";
  }

  /** The error word this CLI gives a turn that ended on a usage limit; blank when it names none. */
  default String rateLimitError() {
    return "";
  }

  /** The reasons a session ends that a new start follows at once, so they are not an end. */
  default Set<String> continuingEnds() {
    return Set.of();
  }

  /**
   * The answer that keeps this CLI's turn going with {@code reason} as its next input; blank where
   * it cannot.
   */
  default String refusedTurnEnd(String reason) {
    return "";
  }

  /**
   * The answer that stops a typed prompt from reaching the model, {@code reason} shown; blank where
   * it cannot.
   */
  default String blockedPrompt(String reason) {
    return "";
  }

  /**
   * The answer that shows {@code line} to the human and not to the model; blank where this CLI
   * cannot.
   */
  default String toldTheHuman(String line) {
    return "";
  }
}
