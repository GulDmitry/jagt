package dev.jagt.orchestrator.guard.shell;

import java.util.Optional;

/** The word being read: its text with quotes removed, and whether any part of it began. */
final class CurrentWord {

  private String text = "";
  private boolean started;

  void append(String more) {
    text += more;
    started = true;
  }

  void append(char c) {
    append(String.valueOf(c));
  }

  boolean isStarted() {
    return started;
  }

  boolean isDollar() {
    return started && "$".equals(text);
  }

  boolean isDigits() {
    return started && text.chars().allMatch(Character::isDigit);
  }

  void clear() {
    text = "";
    started = false;
  }

  /** The finished word, when one began; the word is empty again. */
  Optional<String> take() {
    if (!started) {
      return Optional.empty();
    }
    String finished = text;
    clear();
    return Optional.of(finished);
  }
}
