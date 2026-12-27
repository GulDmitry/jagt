package dev.jagt.orchestrator.protocol;

import java.util.Locale;
import java.util.Set;

/** The words a writer puts where a failure or cause is asked and there is none. */
public final class NoCause {

  private static final Set<String> WORDS = Set.of("none", "n/a", "no", "null", "nil", "-");

  private NoCause() {}

  /** True for blank text and for a word that says there is nothing. */
  public static boolean says(String text) {
    String said = text.strip().toLowerCase(Locale.ROOT);
    return said.isEmpty() || WORDS.contains(said.replaceFirst("\\.$", ""));
  }

  /** Blank where {@code text} says there is nothing, else {@code text}. */
  public static String orBlank(String text) {
    return says(text) ? "" : text;
  }
}
