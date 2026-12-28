package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.Trigger;

class JobSchedulerFailuresTest {

  private final JobSchedulerWorldModel world = JobSchedulerWorldModel.of();

  @Test
  void booksFailedRunAgainstItsOwnJobAndStillRunsTheRest() {
    BackgroundJob failing = mock(BackgroundJob.class, CALLS_REAL_METHODS);
    when(failing.id()).thenReturn("archive-logs");
    doThrow(new IllegalStateException("disk full")).when(failing).run();
    JobScheduler both = world.scheduling(failing, world.job());
    both.start();
    verify(world.scheduler(), times(2)).schedule(world.work().capture(), any(Trigger.class));

    world.work().getAllValues().forEach(Runnable::run);

    verify(world.job()).run();
    assertThat(both.statuses(1_000))
        .extracting(JobScheduler.Status::id, JobScheduler.Status::lastError)
        .containsExactly(
            tuple("archive-logs", "java.lang.IllegalStateException: disk full"),
            tuple("poll-reviews", null));
  }

  @Test
  void logsNoErrorForRunWhoseCommandStoppedWithJagt() {
    doThrow(new Processes.Stopped(List.of("claude"))).when(world.job()).run();
    world.start(world.jobs());
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      world.work().getValue().run();

      assertThat(log.events()).filteredOn(event -> event.getLevel() == Level.ERROR).isEmpty();
    }
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void dropsRunAtInfoAndCountsNoFailureForTaskThatMovedOnWhileItRead() {
    doThrow(new TaskMovedOn("ABC-42")).when(world.job()).run();
    world.start(world.jobs());
    try (FakeLogCapture log = new FakeLogCapture(JobExecution.class)) {
      world.work().getValue().run();

      assertThat(log.events())
          .filteredOn(event -> "job dropped".equals(event.getMessage()))
          .singleElement()
          .satisfies(event -> assertThat(event.getLevel()).isEqualTo(Level.INFO));
      assertThat(log.events()).filteredOn(event -> event.getLevel() == Level.ERROR).isEmpty();
    }
    assertThat(world.jobs().summary(1_000).failing()).isEmpty();
  }

  @Test
  void countsNoFailureForRunTheOpenAssistantBreakerRefused() {
    doThrow(new AssistantUnavailable("529 Overloaded")).when(world.job()).run();
    world.start(world.jobs());

    world.work().getValue().run();

    assertThat(world.jobs().summary(1_000).failing()).isEmpty();
  }

  @Test
  void logsJobFailingTheSameWayOnEveryRunAsAnErrorOnce() {
    doThrow(new IllegalStateException("no tmux server")).when(world.job()).run();
    world.start(world.jobs());
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      world.runWork(3);

      assertThat(log.events()).filteredOn(event -> event.getLevel() == Level.ERROR).hasSize(1);
    }
  }

  @Test
  void logsJobStillFailingTheSameWayAgainAsAnErrorWithItsRepeatsOncePerHour() {
    FakeClock clock = new FakeClock();
    JobScheduler hourly = world.schedulingOn(clock);
    doThrow(new IllegalStateException("no tmux server")).when(world.job()).run();
    world.start(hourly);
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      world.runWorkEvery(clock, Duration.ofMinutes(30), 5);

      List<ILoggingEvent> errors =
          log.events().stream().filter(event -> event.getLevel() == Level.ERROR).toList();
      assertThat(errors).hasSize(3);
      assertThat(errors.get(1).getKeyValuePairs())
          .extracting("key", "value")
          .contains(tuple("repeats", 2));
      assertThat(errors.get(2).getKeyValuePairs())
          .extracting("key", "value")
          .contains(tuple("repeats", 2));
    }
  }

  @Test
  void countsRepeatsOfTheNewCauseAloneWhenJobSwitchesCause() {
    FakeClock clock = new FakeClock();
    JobScheduler hourly = world.schedulingOn(clock);
    doThrow(new IllegalStateException("no tmux server"))
        .doThrow(new IllegalStateException("no tmux server"))
        .doThrow(new IllegalStateException("disk full"))
        .doThrow(new IllegalStateException("disk full"))
        .when(world.job())
        .run();
    world.start(hourly);
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      world.runWork(3);
      clock.advance(Duration.ofHours(1));
      world.runWork(1);

      List<ILoggingEvent> errors =
          log.events().stream().filter(event -> event.getLevel() == Level.ERROR).toList();
      assertThat(errors.getLast().getKeyValuePairs())
          .extracting("key", "value")
          .contains(tuple("repeats", 1));
    }
  }

  @Test
  void reportsFailingJobRecoveredOnItsFirstRunThatDoesNotThrow() {
    doThrow(new IllegalStateException("no tmux server"))
        .doReturn(JobOutcome.ran())
        .when(world.job())
        .run();
    world.start(world.jobs());
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      world.runWork(2);

      assertThat(log.events())
          .extracting(ILoggingEvent::getMessage)
          .containsExactly("job failed", "job recovered");
    }
  }

  @Test
  void keepsNextRunAndLogsErrorNamingJobWhenItsScheduleComputationThrows() {
    when(world.job().every()).thenThrow(new IllegalStateException("bad period"));
    world.jobs().start();
    verify(world.scheduler()).schedule(any(Runnable.class), world.trigger().capture());
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      Instant next = world.trigger().getValue().nextExecution(world.ranAtOneSecond());

      assertThat(next).isEqualTo(Instant.ofEpochMilli(2_000));
      List<ILoggingEvent> errors =
          log.events().stream().filter(event -> event.getLevel() == Level.ERROR).toList();
      assertThat(errors).hasSize(1);
      assertThat(errors.getFirst().getKeyValuePairs())
          .extracting("key", "value")
          .contains(tuple("job", "poll-reviews"));
    }
  }
}
