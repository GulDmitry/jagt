package dev.jagt.orchestrator.command.host;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.command.stats.DurationFormat;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JobsCommand implements GlobalCommand {

  private final JobScheduler jobs;
  private final Clock clock;

  @Override
  public String id() {
    return "jobs";
  }

  @Override
  public int rank() {
    return 150;
  }

  @Override
  public String part() {
    return "jobs";
  }

  @Override
  public String hint() {
    return "what runs unattended, how often, and when each one runs next";
  }

  @Override
  public boolean report() {
    return true;
  }

  @Override
  public String run(String tail) {
    long now = clock.millis();
    return render(jobs.statuses(now), now);
  }

  static String render(List<JobScheduler.Status> statuses, long now) {
    if (statuses.isEmpty()) {
      return "no jobs registered — nothing runs unattended.";
    }
    List<String> lines = new ArrayList<>();
    lines.add("jobs (nobody watches these):");
    for (JobScheduler.Status job : statuses) {
      lines.add(
          "  %-13s %-12s %-14s %-14s %s"
              .formatted(job.id(), cadence(job), last(job, now), next(job, now), job.describe()));
      if (job.lastError() != null) {
        lines.add(" ".repeat(16) + "last run failed: " + job.lastError());
      }
      if (job.summary() != null) {
        lines.add(" ".repeat(16) + "last summary: " + job.summary());
      }
    }
    return String.join("\n", lines);
  }

  private static String cadence(JobScheduler.Status job) {
    if (job.cron() != null) {
      return "cron " + job.cron();
    }
    return job.every() == null
        ? "at startup"
        : "every " + DurationFormat.countdown(job.every().toMillis());
  }

  private static String last(JobScheduler.Status job, long now) {
    if (job.running()) {
      return "running now";
    }
    return job.lastStartedAt() == null
        ? "never run"
        : "ran " + DurationFormat.compact(now - job.lastStartedAt()) + " ago";
  }

  private static String next(JobScheduler.Status job, long now) {
    return job.nextRunAt() == null
        ? "-"
        : "next in " + DurationFormat.countdown(job.nextRunAt() - now);
  }
}
