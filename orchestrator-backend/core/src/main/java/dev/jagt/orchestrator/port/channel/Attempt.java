package dev.jagt.orchestrator.port.channel;

import java.util.Map;

/**
 * Which try of one delivery a message is. The key is the same on every try and every restart, so a
 * channel can tell its own earlier post from a new one.
 */
public record Attempt(
    String deliveryKey, int number, boolean test, Map<String, String> placeholders) {

  public Attempt {
    placeholders = Map.copyOf(placeholders);
  }

  /** A delivery nothing records: no key, a single try. */
  public static Attempt untracked() {
    return new Attempt("", 1, false, Map.of());
  }
}
