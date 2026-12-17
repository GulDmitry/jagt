package dev.jagt.orchestrator.job.scheduler;

import dev.jagt.orchestrator.job.BackgroundJob;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jspecify.annotations.Nullable;

final class JobRun {

  private final JobFailures failures;
  private final AtomicBoolean running = new AtomicBoolean();
  private volatile long nextAt;
  private volatile @Nullable Long startedAt;
  private volatile @Nullable Duration every;
  private volatile @Nullable ScheduledFuture<?> future;

  JobRun(JobFailures failures) {
    this.failures = failures;
  }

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
  @Nullable Instant next(@Nullable Duration interval, Instant started) {
    every = interval;
    if (interval == null) {
      nextAt = Long.MAX_VALUE;
      return null;
    }
    Instant next = started.plus(interval);
    nextAt = next.toEpochMilli();
    return next;
  }

  @Nullable Duration lastEvery() {
    return every;
  }

  JobScheduler.Status status(BackgroundJob job, long now, @Nullable Duration interval) {
    // Never behind the present: a job that has not run yet is due at the tick about to
    // happen.
    Long next = nextAt == Long.MAX_VALUE ? null : Math.max(nextAt, now);
    return new JobScheduler.Status(
        job.id(),
        job.describe(),
        interval,
        startedAt,
        failures.cause(),
        next,
        running.get(),
        Objects.requireNonNullElse(job.serves(), BackgroundJob.Serves.HOUSEKEEPING).label());
  }
}
