package dev.jagt.orchestrator.job.scheduler;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jspecify.annotations.Nullable;

/** When one job runs next, whether by its interval, its cron or a human's asking. */
final class JobCadence {

  private final AtomicBoolean forced = new AtomicBoolean();
  private volatile long nextAt;
  private volatile @Nullable Duration every;

  void due() {
    nextAt = 0;
    forced.set(true);
  }

  /** Whether a run was asked for by hand since the last read: it is due at once, cron or not. */
  boolean takeForced() {
    return forced.getAndSet(false);
  }

  /** Stamped from the start of the last run, not its end. */
  @Nullable Instant afterStart(@Nullable Duration interval, Instant started) {
    every = interval;
    return interval == null ? at(null) : at(started.plus(interval));
  }

  /** The instant a cron named, or none where it names none. */
  @Nullable Instant at(@Nullable Instant next) {
    nextAt = next == null ? Long.MAX_VALUE : next.toEpochMilli();
    return next;
  }

  @Nullable Duration lastEvery() {
    return every;
  }

  /** Never behind {@code now}: a job that has not run yet is due at the tick about to happen. */
  @Nullable Long nextRunAt(long now) {
    return nextAt == Long.MAX_VALUE ? null : Math.max(nextAt, now);
  }
}
