package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;

class JobSchedulerFailuresTest {

  private final BackgroundJob job = mock(BackgroundJob.class);
  private final TaskScheduler scheduler = mock(TaskScheduler.class);
  private final StateService state = mock(StateService.class);
  private final ArgumentCaptor<Runnable> work = ArgumentCaptor.captor();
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
  void booksFailedRunAgainstItsOwnJobAndStillRunsTheRest() {
    BackgroundJob failing = mock(BackgroundJob.class);
    when(failing.id()).thenReturn("archive-logs");
    doThrow(new IllegalStateException("disk full")).when(failing).run();
    JobScheduler both =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(failing, job), List.of(), new JobFaultBook()),
            scheduler,
            new FakeClock(),
            state,
            mock(BoardStop.class));
    both.start();
    verify(scheduler, times(2)).schedule(work.capture(), any(Trigger.class));

    work.getAllValues().forEach(Runnable::run);

    verify(job).run();
    assertThat(both.statuses(1_000))
        .extracting(JobScheduler.Status::id, JobScheduler.Status::lastError)
        .containsExactly(
            tuple("archive-logs", "java.lang.IllegalStateException: disk full"),
            tuple("poll-reviews", null));
  }

  @Test
  void logsNoErrorForRunWhoseCommandStoppedWithJagt() {
    doThrow(new Processes.Stopped(List.of("claude"))).when(job).run();
    jobs.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      work.getValue().run();

      assertThat(log.events()).filteredOn(event -> event.getLevel() == Level.ERROR).isEmpty();
    }
  }

  @Test
  void countsNoFailureForRunTheOpenAssistantBreakerRefused() {
    doThrow(new AssistantUnavailable("529 Overloaded")).when(job).run();
    jobs.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));

    work.getValue().run();

    assertThat(jobs.summary(1_000).failing()).isEmpty();
  }

  @Test
  void logsJobFailingTheSameWayOnEveryRunAsAnErrorOnce() {
    doThrow(new IllegalStateException("no tmux server")).when(job).run();
    jobs.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      work.getValue().run();
      work.getValue().run();
      work.getValue().run();

      assertThat(log.events()).filteredOn(event -> event.getLevel() == Level.ERROR).hasSize(1);
    }
  }

  @Test
  void logsJobStillFailingTheSameWayAgainAsAnErrorWithItsRepeatsOncePerHour() {
    FakeClock clock = new FakeClock();
    JobScheduler hourly =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job), List.of(), new JobFaultBook()),
            scheduler,
            clock,
            state,
            mock(BoardStop.class));
    doThrow(new IllegalStateException("no tmux server")).when(job).run();
    hourly.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      work.getValue().run();
      clock.advance(Duration.ofMinutes(30));
      work.getValue().run();
      clock.advance(Duration.ofMinutes(30));
      work.getValue().run();
      clock.advance(Duration.ofMinutes(30));
      work.getValue().run();
      clock.advance(Duration.ofMinutes(30));
      work.getValue().run();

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
    JobScheduler hourly =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job), List.of(), new JobFaultBook()),
            scheduler,
            clock,
            state,
            mock(BoardStop.class));
    doThrow(new IllegalStateException("no tmux server"))
        .doThrow(new IllegalStateException("no tmux server"))
        .doThrow(new IllegalStateException("disk full"))
        .doThrow(new IllegalStateException("disk full"))
        .when(job)
        .run();
    hourly.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      work.getValue().run();
      work.getValue().run();
      work.getValue().run();
      clock.advance(Duration.ofHours(1));
      work.getValue().run();

      List<ILoggingEvent> errors =
          log.events().stream().filter(event -> event.getLevel() == Level.ERROR).toList();
      assertThat(errors.getLast().getKeyValuePairs())
          .extracting("key", "value")
          .contains(tuple("repeats", 1));
    }
  }

  @Test
  void reportsFailingJobRecoveredOnItsFirstRunThatDoesNotThrow() {
    doThrow(new IllegalStateException("no tmux server")).doNothing().when(job).run();
    jobs.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      work.getValue().run();
      work.getValue().run();

      assertThat(log.events())
          .extracting(ILoggingEvent::getMessage)
          .containsExactly("job failed", "job recovered");
    }
  }
}
