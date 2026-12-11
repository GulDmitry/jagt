package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.SimpleTriggerContext;

class JobSchedulerTest {

  private final BackgroundJob job = mock(BackgroundJob.class);
  private final TaskScheduler scheduler = mock(TaskScheduler.class);
  private final StateService state = mock(StateService.class);
  private final ArgumentCaptor<Runnable> work = ArgumentCaptor.captor();
  private final ArgumentCaptor<Trigger> trigger = ArgumentCaptor.captor();
  private final SimpleTriggerContext ranAtOneSecond =
      new SimpleTriggerContext(
          Instant.ofEpochMilli(1_000), Instant.ofEpochMilli(1_000), Instant.ofEpochMilli(1_500));

  private JobScheduler jobs;

  @BeforeEach
  void oneJobDeclared() {
    when(job.id()).thenReturn("poll-reviews");
    jobs =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job), List.of(), new JobFaultBook()),
            scheduler,
            new FakeClock(),
            state,
            mock(BoardStop.class));
  }

  @Test
  void schedulesNoJobBeforeTheStartHasPassedItsChecks() {
    verify(scheduler, never()).schedule(any(Runnable.class), any(Trigger.class));
  }

  @Test
  void runsJobsOnTheScheduleOnceTheStartHasPassedItsChecks() {
    jobs.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));
    work.getValue().run();

    verify(job).run();
  }

  @Test
  void runsNoJobWhileTheBoardIsStopped() {
    BoardStop stopped = mock(BoardStop.class);
    when(stopped.stopped()).thenReturn(true);
    BackgroundJob sourced = mock(BackgroundJob.class);
    when(sourced.id()).thenReturn("audit-check");
    JobScheduler halted =
        new JobScheduler(
            new JobScheduler.Catalog(
                List.of(job), List.of(() -> List.of(sourced)), new JobFaultBook()),
            scheduler,
            new FakeClock(),
            state,
            stopped);
    halted.start();
    verify(scheduler, times(2)).schedule(work.capture(), any(Trigger.class));

    work.getAllValues().forEach(Runnable::run);

    verify(job, never()).run();
    verify(sourced, never()).run();
  }

  @Test
  void dueAtOnceTheFirstTimeItIsAsked() {
    when(job.every()).thenReturn(Duration.ofMinutes(1));
    JobScheduler fixed =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job), List.of(), new JobFaultBook()),
            scheduler,
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            state,
            mock(BoardStop.class));
    fixed.start();
    verify(scheduler).schedule(any(Runnable.class), trigger.capture());

    Instant next = trigger.getValue().nextExecution(new SimpleTriggerContext());

    assertThat(next).isEqualTo(Instant.ofEpochMilli(1_000));
  }

  @Test
  void stampsTheNextRunFromTheStartOfTheLastOne() {
    when(job.every()).thenReturn(Duration.ofMinutes(1));
    jobs.start();
    verify(scheduler).schedule(any(Runnable.class), trigger.capture());

    Instant next =
        trigger
            .getValue()
            .nextExecution(
                new SimpleTriggerContext(
                    Instant.ofEpochMilli(1_000),
                    Instant.ofEpochMilli(1_000),
                    Instant.ofEpochMilli(90_000)));

    assertThat(next).isEqualTo(Instant.ofEpochMilli(61_000));
  }

  @Test
  void reportsTheLastIntervalJobNamedWhenItCanNoLongerSayIt() {
    when(job.every())
        .thenReturn(Duration.ofMinutes(1))
        .thenThrow(new IllegalStateException("config unreadable"));
    jobs.start();
    verify(scheduler).schedule(any(Runnable.class), trigger.capture());
    trigger.getValue().nextExecution(ranAtOneSecond);

    assertThat(jobs.statuses(2_000))
        .extracting(JobScheduler.Status::every)
        .containsExactly(Duration.ofMinutes(1));
  }

  @Test
  void runsJobWithNoIntervalOnceAndThenReportsNoNextRun() {
    when(job.every()).thenReturn(null);
    jobs.start();
    verify(scheduler).schedule(any(Runnable.class), trigger.capture());

    Instant next = trigger.getValue().nextExecution(ranAtOneSecond);

    assertThat(next).isNull();
    assertThat(jobs.statuses(5_000_000))
        .singleElement()
        .extracting(JobScheduler.Status::nextRunAt)
        .isNull();
  }
}
