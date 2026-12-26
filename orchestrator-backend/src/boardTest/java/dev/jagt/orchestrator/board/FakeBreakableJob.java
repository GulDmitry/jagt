package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

final class FakeBreakableJob implements BackgroundJob {
  private volatile boolean broken;
  private volatile @Nullable CountDownLatch latch;
  private final ObjectProvider<JobScheduler> jobs;
  private final Clock clock;

  FakeBreakableJob(ObjectProvider<JobScheduler> jobs, Clock clock) {
    this.jobs = jobs;
    this.clock = clock;
  }

  long nowMillis() {
    return clock.millis();
  }

  void holdRunsOn(CountDownLatch release) {
    latch = release;
  }

  void breakIt() {
    broken = true;
  }

  boolean repair() {
    boolean was = broken;
    broken = false;
    if (was) {
      jobs.getObject().runNow(id());
    }
    return was;
  }

  boolean failing() {
    return jobs.getObject().statuses(nowMillis()).stream()
        .anyMatch(status -> status.id().equals(id()) && status.lastError() != null);
  }

  boolean idleAfterRunning() {
    return jobs.getObject().statuses(0).stream()
        .anyMatch(status ->
            status.id().equals(id()) && status.lastStartedAt() != null && !status.running());
  }

  @Override
  public String id() {
    return "breakable";
  }

  @Override
  public String describe() {
    return "fails once broken";
  }

  @Override
  public @Nullable Duration every() {
    return Duration.ofHours(1);
  }

  @Override
  public JobOutcome run() {
    CountDownLatch held = latch;
    if (held != null) {
      try {
        held.await();
      } catch (InterruptedException _) {
        Thread.currentThread().interrupt();
        return JobOutcome.skipped("interrupted");
      }
    }
    if (broken) {
      throw new IllegalStateException("job broken");
    }
    return JobOutcome.ran();
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class OnlyThisJob {

    @Bean
    @Primary
    JobScheduler.Catalog onlyTheBreakableJob(FakeBreakableJob breakable) {
      return new JobScheduler.Catalog(List.of(breakable), List.of());
    }
  }
}
