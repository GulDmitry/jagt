package dev.jagt.orchestrator.e2e;

import static org.awaitility.Awaitility.await;

import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import java.time.Duration;

final class JobsWorldModel {

  private static final Duration WAIT_CEILING = Duration.ofMinutes(5);

  private JobsWorldModel() {}

  static void awaitFullRunStartedAfterNow(JobScheduler jobs, String job) {
    long since = System.currentTimeMillis();
    await("job '" + job + "' accepts a run on request")
        .atMost(WAIT_CEILING)
        .pollInterval(Duration.ofMillis(100))
        .until(() -> {
          try {
            jobs.runNow(job);
            return true;
          } catch (IllegalStateException _) {
            return false;
          }
        });
    await("job '" + job + "' ends a run it started after the request")
        .atMost(WAIT_CEILING)
        .pollInterval(Duration.ofMillis(100))
        .until(() ->
            jobs.statuses(since).stream()
                .filter(status -> status.id().equals(job))
                .anyMatch(status ->
                    !status.running()
                        && status.lastStartedAt() != null
                        && status.lastStartedAt() >= since));
  }
}
