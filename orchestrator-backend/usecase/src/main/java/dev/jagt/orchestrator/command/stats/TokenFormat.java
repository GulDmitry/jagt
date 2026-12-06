package dev.jagt.orchestrator.command.stats;

import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Locale;

/**
 * How a token count is written in a fixed-width column — one owner, shared by every view that shows
 * one.
 */
public final class TokenFormat {

  private static final char AT_LEAST = 0x2265;

  private static final long KILO = 1_000;
  private static final long ROUNDS_UP_TO_MEGA = 999_500;

  private TokenFormat() {}

  /**
   * {@code 812}, {@code 4.8k}, {@code 64k}, {@code 1.2M} — at most six characters, one decimal only
   * below ten units. Locale.ROOT on purpose: the default would print "4,8k" on a comma-decimal
   * machine.
   */
  public static String compact(long tokens) {
    if (tokens < KILO) {
      return String.valueOf(tokens);
    }
    if (tokens < ROUNDS_UP_TO_MEGA) {
      // The cutoffs are where %.1f would ROUND UP into two digits ("10.0k"), not a round 10 000.
      return tokens < 9_950
          ? String.format(Locale.ROOT, "%.1fk", tokens / 1_000d)
          : Math.round(tokens / 1_000d) + "k";
    }
    return tokens < 9_950_000
        ? String.format(Locale.ROOT, "%.1fM", tokens / 1_000_000d)
        : Math.round(tokens / 1_000_000d) + "M";
  }

  /** {@code 1.25}, or &ge;1.25 where a call of an unpriced model is missing from it. */
  public static String cost(TokenUsage usage) {
    return (usage.costIsLowerBound() ? String.valueOf(AT_LEAST) : "")
        + String.format(Locale.ROOT, "%.2f", usage.costUsd());
  }
}
