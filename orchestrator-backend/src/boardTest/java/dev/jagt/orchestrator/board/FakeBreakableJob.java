package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobScheduler;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;

final class FakeBreakableJob implements BackgroundJob {
  private volatile boolean broken;
  private final ObjectProvider<JobScheduler> jobs;

  FakeBreakableJob(ObjectProvider<JobScheduler> jobs) {
    this.jobs = jobs;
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
    return jobs.getObject().statuses(System.currentTimeMillis()).stream()
        .anyMatch(status -> status.id().equals(id()) && status.lastError() != null);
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
    return null;
  }

  @Override
  public void run() {
    if (broken) {
      throw new IllegalStateException("job broken");
    }
  }
}
