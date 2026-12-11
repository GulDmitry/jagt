package dev.jagt.orchestrator.job;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jspecify.annotations.Nullable;

final class JobRun {

  private static final Duration RETRY = Duration.ofSeconds(1);

  private final JobFailures failures = new JobFailures();
  private final AtomicBoolean running = new AtomicBoolean();
  private volatile long nextAt;
  private volatile @Nullable Long startedAt;
  private volatile @Nullable Duration every;
  private volatile @Nullable ScheduledFuture<?> future;

  JobFailures failures() {
    return failures;
  }

  boolean isRunning() {
    return running.get();
  }

  boolean begin(long now) {
    if (!running.compareAndSet(false, true)) {
      return false;
    }
    startedAt = now;
    return true;
  }

  void finish() {
    running.set(false);
  }

  void due() {
    nextAt = 0;
  }

  void scheduled(@Nullable ScheduledFuture<?> scheduled) {
    future = scheduled;
  }

  void cancel() {
    ScheduledFuture<?> pending = future;
    if (pending != null) {
      pending.cancel(false);
    }
  }

  /**
   * Stamped from the start of the last run, not its end: a job that outlasts its interval is due
   * again at once.
   */
  // a job is a plug-in: whatever its interval read throws is reported and retried
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  @Nullable Instant next(BackgroundJob job, Instant started, long now) {
    try {
      every = job.every();
    } catch (RuntimeException e) {
      failures.fail(job.id(), e, now);
      return started.plus(RETRY);
    }
    Duration interval = every;
    if (interval == null) {
      nextAt = Long.MAX_VALUE;
      return null;
    }
    Instant next = started.plus(interval);
    nextAt = next.toEpochMilli();
    return next;
  }

  JobScheduler.Status status(BackgroundJob job, long now) {
    // Never behind the present: a job that has not run yet is due at the tick about to
    // happen.
    Long next = nextAt == Long.MAX_VALUE ? null : Math.max(nextAt, now);
    return new JobScheduler.Status(
        job.id(),
        job.describe(),
        every(job),
        startedAt,
        failures.cause(),
        next,
        running.get(),
        Objects.requireNonNullElse(job.serves(), BackgroundJob.Serves.HOUSEKEEPING).label());
  }

  /**
   * The last interval a job named stands in for one it cannot: a report answers for all of them.
   */
  // a job is a plug-in: whatever its interval read throws, the last interval stands
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private @Nullable Duration every(BackgroundJob job) {
    try {
      return job.every();
    } catch (RuntimeException _) {
      return every;
    }
  }
}
