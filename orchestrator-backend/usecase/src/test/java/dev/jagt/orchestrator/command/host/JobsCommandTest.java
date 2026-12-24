package dev.jagt.orchestrator.command.host;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class JobsCommandTest {

  @Test
  void showsHowOftenJobRunsAndHowLongUntilItsNextRun() {
    long now = 1_700_000_000_000L;
    JobScheduler.Status status =
        new JobScheduler.Status(
            "poll-reviews",
            "reads open review requests",
            Duration.ofMinutes(5),
            new JobScheduler.Status.Last(now - 120_000, null, null),
            now + 180_000,
            false,
            "housekeeping",
            null);

    String rendered = JobsCommand.render(List.of(status), now);

    assertThat(rendered)
        .contains(
            "poll-reviews", "every 5m", "ran 2m ago", "next in 3m", "reads open review requests");
  }

  @Test
  void saysStartupOnlyJobHasNoNextRun() {
    long now = 1_700_000_000_000L;
    JobScheduler.Status status =
        new JobScheduler.Status(
            "scan-orphans",
            "warns about worktrees no task owns",
            null,
            new JobScheduler.Status.Last(now - 3_600_000, null, null),
            null,
            false,
            "housekeeping",
            null);

    String rendered = JobsCommand.render(List.of(status), now);

    assertThat(rendered).contains("at startup", "ran 1h ago").doesNotContain("next in");
  }

  @Test
  void saysJobIsRunningNowInsteadOfHowLongAgoItRan() {
    long now = 1_700_000_000_000L;
    JobScheduler.Status status =
        new JobScheduler.Status(
            "poll-reviews",
            "reads open review requests",
            Duration.ofMinutes(5),
            new JobScheduler.Status.Last(now - 120_000, null, null),
            now + 180_000,
            true,
            "housekeeping",
            null);

    String rendered = JobsCommand.render(List.of(status), now);

    assertThat(rendered).contains("running now").doesNotContain("ran 2m ago");
  }

  @Test
  void putsTheErrorOfFailedRunOnItsOwnLineUnderTheRow() {
    long now = 1_700_000_000_000L;
    JobScheduler.Status status =
        new JobScheduler.Status(
            "archive-logs",
            "trims the log activity is read back from",
            Duration.ofHours(1),
            new JobScheduler.Status.Last(
                now - 60_000, "java.lang.IllegalStateException: disk full", null),
            now + 3_540_000,
            false,
            "housekeeping",
            null);

    String rendered = JobsCommand.render(List.of(status), now);

    assertThat(rendered)
        .contains("archive-logs")
        .contains("\n                last run failed: java.lang.IllegalStateException: disk full");
  }

  @Test
  void saysNothingRunsUnattendedWhereNoJobIsRegistered() {
    assertThat(JobsCommand.render(List.of(), 1_700_000_000_000L))
        .isEqualTo("no jobs registered — nothing runs unattended.");
  }

  @Test
  void showsCronJobByItsScheduleAndItsLastSummary() {
    long now = 1_700_000_000_000L;
    JobScheduler.Status status =
        new JobScheduler.Status(
            "sweep",
            "your own job",
            null,
            new JobScheduler.Status.Last(now - 120_000, null, "3 stale"),
            now + 180_000,
            false,
            "housekeeping",
            "0 0 7 * * *");

    String rendered = JobsCommand.render(List.of(status), now);

    assertThat(rendered).contains("cron 0 0 7 * * *", "last summary: 3 stale");
  }
}
