package dev.jagt.orchestrator.job.scheduler;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.ScheduledJob;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.SimpleTriggerContext;

record JobSchedulerWorldModel(
    BackgroundJob job,
    TaskScheduler scheduler,
    StateService state,
    ArgumentCaptor<Runnable> work,
    ArgumentCaptor<Trigger> trigger,
    SimpleTriggerContext ranAtOneSecond,
    JobScheduler jobs) {

  static JobSchedulerWorldModel of() {
    BackgroundJob job = mock(BackgroundJob.class, CALLS_REAL_METHODS);
    when(job.id()).thenReturn("poll-reviews");
    when(job.run()).thenReturn(JobOutcome.ran());
    TaskScheduler scheduler = mock(TaskScheduler.class);
    StateService state = mock(StateService.class);
    return new JobSchedulerWorldModel(
        job,
        scheduler,
        state,
        ArgumentCaptor.captor(),
        ArgumentCaptor.captor(),
        new SimpleTriggerContext(
            Instant.ofEpochMilli(1_000), Instant.ofEpochMilli(1_000), Instant.ofEpochMilli(1_500)),
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job), List.of()),
            scheduler,
            runner(new FakeClock(), new JobFaultBook(), state, mock(BoardStop.class))));
  }

  static JobRunner runner(Clock clock, JobFaultBook book, StateService state, BoardStop stop) {
    return new JobRunner(
        clock, new JobExecution(stop, book, state), mock(ApplicationEventPublisher.class));
  }

  JobScheduler scheduling(ScheduledJob... declared) {
    return scheduling(new FakeClock(), new JobFaultBook(), declared);
  }

  JobScheduler scheduling(Clock clock, JobFaultBook book, ScheduledJob... declared) {
    return new JobScheduler(
        new JobScheduler.Catalog(List.of(declared), List.of()),
        scheduler,
        runner(clock, book, state, mock(BoardStop.class)));
  }

  JobScheduler schedulingOn(Clock clock) {
    return scheduling(clock, new JobFaultBook(), job);
  }

  void start(JobScheduler started) {
    started.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));
  }

  void startFaultingAround(JobOutcome between) {
    doReturn(JobOutcome.faulted("host unreachable"))
        .doReturn(between)
        .doReturn(JobOutcome.faulted("host unreachable"))
        .when(job)
        .run();
    start(jobs());
  }

  void runWork(int times) {
    for (int run = 0; run < times; run++) {
      work.getValue().run();
    }
  }

  void runWorkEvery(FakeClock clock, Duration step, int times) {
    for (int run = 0; run < times; run++) {
      if (run > 0) {
        clock.advance(step);
      }
      work.getValue().run();
    }
  }
}
