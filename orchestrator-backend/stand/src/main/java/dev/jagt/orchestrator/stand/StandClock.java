package dev.jagt.orchestrator.stand;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

public final class StandClock {

  private static final Clock WALL = Clock.systemUTC();

  private StandClock() {}

  public static Clock clock() {
    return WALL;
  }

  public static Instant now() {
    return Instant.now(WALL);
  }

  public static void pause(Duration duration) {
    try {
      // the interval between two polls of a condition no event announces
      Thread.sleep(duration);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new StandFailure("interrupted while pausing " + duration, e);
    }
  }
}
