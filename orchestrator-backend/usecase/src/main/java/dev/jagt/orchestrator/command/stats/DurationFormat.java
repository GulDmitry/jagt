package dev.jagt.orchestrator.command.stats;

import java.util.concurrent.TimeUnit;

/**
 * How an elapsed time is written in a fixed-width column — one owner, shared by every view that
 * shows one.
 */
public final class DurationFormat {

  private static final long MINUTE_SECONDS = TimeUnit.MINUTES.toSeconds(1);
  private static final long MINUTES_PER_HOUR = TimeUnit.HOURS.toMinutes(1);

  private DurationFormat() {}

  /** Seconds matter while the wait is under a minute, where "0m" would read as "now". */
  public static String countdown(long millis) {
    long seconds = Math.max(0, millis) / 1000;
    if (seconds < MINUTE_SECONDS) {
      return seconds + "s";
    }
    // CEILING, unlike an elapsed age: a wait of ten minutes must not read "9m" for its whole first
    // minute.
    long minutes = (seconds + 59) / 60;
    return minutes < MINUTES_PER_HOUR ? minutes + "m" : (minutes + 59) / 60 + "h";
  }

  /**
   * Coarse on purpose: one glance should say "minutes" or "days", and a second column of digits
   * would not.
   */
  public static String compact(long millis) {
    long minutes = Math.max(0, millis) / 60_000;
    if (minutes < MINUTES_PER_HOUR) {
      return minutes + "m";
    }
    return minutes < 60 * 24 ? minutes / 60 + "h" : minutes / (60 * 24) + "d";
  }
}
