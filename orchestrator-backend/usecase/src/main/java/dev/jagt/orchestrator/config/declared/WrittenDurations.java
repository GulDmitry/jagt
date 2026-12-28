package dev.jagt.orchestrator.config.declared;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.convert.DurationStyle;

/** A duration as a human writes it in {@code jagt.yml}: bare numbers are seconds. */
public final class WrittenDurations {

  private WrittenDurations() {}

  public static Duration parsed(String text, Duration unread) {
    try {
      return DurationStyle.detectAndParse(text.strip(), ChronoUnit.SECONDS);
    } catch (IllegalArgumentException _) {
      return unread;
    }
  }
}
