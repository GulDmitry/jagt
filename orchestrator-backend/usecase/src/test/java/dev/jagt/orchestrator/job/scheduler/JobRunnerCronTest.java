package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.scheduling.support.SimpleTriggerContext;

class JobRunnerCronTest {

  private final BackgroundJob job = mock(BackgroundJob.class, CALLS_REAL_METHODS);
  private final JobRun run =
      new JobRun(new JobFailures(LoggerFactory.getLogger(JobRunnerCronTest.class)));
  private final JobRunner runner =
      new JobRunner(
          new FakeClock(),
          new JobExecution(mock(BoardStop.class), new JobFaultBook(), mock(StateService.class)),
          mock(ApplicationEventPublisher.class));

  JobRunnerCronTest() {
    when(job.id()).thenReturn("sweep");
    when(job.cron()).thenReturn(Optional.of(CronExpression.parse("0 0 12 * * *")));
  }

  @Test
  void waitsForTheNextCronTickInUtcInsteadOfRunningAtStart() {
    Instant next = runner.next(job, run, new SimpleTriggerContext());

    assertThat(next).isEqualTo(Instant.parse("2026-10-23T12:00:00Z"));
  }

  @Test
  void runsAtOnceWhenAskedForByHandWhereCronWouldWait() {
    run.cadence().due();

    Instant next = runner.next(job, run, new SimpleTriggerContext());

    assertThat(next).isEqualTo(Instant.parse("2026-10-23T10:00:00Z"));
  }

  @Test
  void reportsTheCronTickAsTheNextRunOfTheJob() {
    runner.next(job, run, new SimpleTriggerContext());

    JobScheduler.Status status =
        run.status(job, Instant.parse("2026-10-23T10:00:00Z").toEpochMilli(), null);

    assertThat(status.nextRunAt()).isEqualTo(Instant.parse("2026-10-23T12:00:00Z").toEpochMilli());
  }

  @Test
  @Tag("scenario:unattended-work/a-tick-while-the-last-run-goes")
  void startsNoSecondRunBesideOneStillGoingAtTheTick() {
    run.begin(1_000);

    runner.guarded(job, run).run();

    verify(job, never()).run();
    assertThat(run.isRunning()).isTrue();
  }
}
