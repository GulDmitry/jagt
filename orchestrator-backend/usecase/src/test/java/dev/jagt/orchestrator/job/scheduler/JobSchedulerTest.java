package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.SimpleTriggerContext;

class JobSchedulerTest {

  private final JobSchedulerWorldModel world = JobSchedulerWorldModel.of();

  @Test
  void schedulesNoJobBeforeTheStartHasPassedItsChecks() {
    verify(world.scheduler(), never()).schedule(any(Runnable.class), any(Trigger.class));
  }

  @Test
  void runsJobsOnTheScheduleOnceTheStartHasPassedItsChecks() {
    world.jobs().start();
    verify(world.scheduler()).schedule(world.work().capture(), any(Trigger.class));
    world.work().getValue().run();

    verify(world.job()).run();
  }

  @Test
  void runsNoJobWhileTheBoardIsStopped() {
    BoardStop stopped = mock(BoardStop.class);
    when(stopped.stopped()).thenReturn(true);
    BackgroundJob sourced = mock(BackgroundJob.class);
    when(sourced.id()).thenReturn("audit-check");
    JobScheduler halted =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(world.job()), List.of(() -> List.of(sourced))),
            world.scheduler(),
            JobSchedulerWorldModel.runner(
                new FakeClock(), new JobFaultBook(), world.state(), stopped));
    halted.start();
    verify(world.scheduler(), times(2)).schedule(world.work().capture(), any(Trigger.class));

    world.work().getAllValues().forEach(Runnable::run);

    verify(world.job(), never()).run();
    verify(sourced, never()).run();
  }

  @Test
  void dueAtOnceTheFirstTimeItIsAsked() {
    when(world.job().every()).thenReturn(Duration.ofMinutes(1));
    JobScheduler fixed =
        world.scheduling(
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            new JobFaultBook(),
            world.job());
    fixed.start();
    verify(world.scheduler()).schedule(any(Runnable.class), world.trigger().capture());

    Instant next = world.trigger().getValue().nextExecution(new SimpleTriggerContext());

    assertThat(next).isEqualTo(Instant.ofEpochMilli(1_000));
  }

  @Test
  void stampsTheNextRunFromTheStartOfTheLastOne() {
    when(world.job().every()).thenReturn(Duration.ofMinutes(1));
    world.jobs().start();
    verify(world.scheduler()).schedule(any(Runnable.class), world.trigger().capture());

    Instant next =
        world
            .trigger()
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
    when(world.job().every())
        .thenReturn(Duration.ofMinutes(1))
        .thenThrow(new PortFailure("config unreadable"));
    world.jobs().start();
    verify(world.scheduler()).schedule(any(Runnable.class), world.trigger().capture());
    world.trigger().getValue().nextExecution(world.ranAtOneSecond());

    assertThat(world.jobs().statuses(2_000))
        .extracting(JobScheduler.Status::every)
        .containsExactly(Duration.ofMinutes(1));
  }

  @Test
  void runsJobWithNoIntervalOnceAndThenReportsNoNextRun() {
    when(world.job().every()).thenReturn(null);
    world.jobs().start();
    verify(world.scheduler()).schedule(any(Runnable.class), world.trigger().capture());

    Instant next = world.trigger().getValue().nextExecution(world.ranAtOneSecond());

    assertThat(next).isNull();
    assertThat(world.jobs().statuses(5_000_000))
        .singleElement()
        .extracting(JobScheduler.Status::nextRunAt)
        .isNull();
  }
}
