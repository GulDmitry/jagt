package dev.jagt.orchestrator.port.agent.role;

import java.util.Optional;

/** What a session window of this CLI shows. */
public interface AgentScreen {

  /** Whether {@code screen}, a session's window as shown, holds input typed and not yet sent. */
  default boolean holdsDraft(String screen) {
    return draft(screen).isPresent();
  }

  /**
   * The unsent input {@code screen} shows on its input line, as far as that line goes; empty where
   * none.
   */
  default Optional<String> draft(String screen) {
    return Optional.empty();
  }

  /** Whether {@code screen} shows a turn running, which keys sent now would be lost to. */
  default boolean working(String screen) {
    return false;
  }

  /**
   * Why {@code screen}, a session's window as shown, waits at a prompt jagt never answers; empty
   * where it does not.
   */
  default Optional<String> unansweredPrompt(String screen) {
    return Optional.empty();
  }
}
