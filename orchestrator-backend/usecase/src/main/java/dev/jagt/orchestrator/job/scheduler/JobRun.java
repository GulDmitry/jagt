package dev.jagt.orchestrator.job.scheduler;

import dev.jagt.orchestrator.job.ScheduledJob;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jspecify.annotations.Nullable;

final class JobRun {

  private final JobFailures failures;
  private final JobCadence cadence = new JobCadence();
  private final AtomicBoolean running = new AtomicBoolean();
  private volatile @Nullable Long startedAt;
  private volatile @Nullable ScheduledFuture<?> future;

  JobRun(JobFailures failures) {
    this.failures = failures;
  }

  JobFailures failures() {
    return failures;
  }

  JobCadence cadence() {
    return cadence;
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

  void scheduled(@Nullable ScheduledFuture<?> scheduled) {
    future = scheduled;
  }

  void cancel() {
    ScheduledFuture<?> pending = future;
    if (pending != null) {
      pending.cancel(false);
    }
  }

  JobScheduler.Status status(ScheduledJob job, long now, @Nullable Duration interval) {
    return new JobScheduler.Status(
        job.id(),
        job.describe(),
        interval,
        new JobScheduler.Status.Last(startedAt, failures.cause(), failures.summary()),
        cadence.nextRunAt(now),
        running.get(),
        Objects.requireNonNullElse(job.serves(), ScheduledJob.Serves.HOUSEKEEPING).label(),
        job.cron().map(Object::toString).orElse(null));
  }
}
