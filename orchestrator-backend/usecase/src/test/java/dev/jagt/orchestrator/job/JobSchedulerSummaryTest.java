package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.SimpleTriggerContext;

class JobSchedulerSummaryTest {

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
  void summarisesTheSoonestRunOfAnythingUnattended() {
    when(job.every()).thenReturn(Duration.ofMinutes(1));
    BackgroundJob later = mock(BackgroundJob.class);
    when(later.id()).thenReturn("clean-recents");
    when(later.every()).thenReturn(Duration.ofHours(1));
    JobScheduler both =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job, later), List.of(), new JobFaultBook()),
            scheduler,
            new FakeClock(),
            state,
            mock(BoardStop.class));
    both.start();
    verify(scheduler, times(2)).schedule(any(Runnable.class), trigger.capture());

    trigger.getAllValues().forEach(each -> each.nextExecution(ranAtOneSecond));

    assertThat(both.summary(1_000)).isEqualTo(new JobScheduler.Summary(2, 61_000L, List.of()));
  }

  @Test
  void summaryNamesJobWhoseLastRunThrewAndItsCauseUntilItsNextCleanRun() {
    doThrow(new IllegalStateException("host unreachable")).when(job).run();
    jobs.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));

    work.getValue().run();

    assertThat(jobs.summary(1_000).failing())
        .containsExactly("poll-reviews: java.lang.IllegalStateException: host unreachable");

    doNothing().when(job).run();
    work.getValue().run();

    assertThat(jobs.summary(1_000).failing()).isEmpty();
  }

  @Test
  void summaryNamesJobThatCaughtFailureItselfAndItsCauseUntilItsNextCleanRun() {
    JobFaultBook book = new JobFaultBook();
    JobScheduler booking =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job), List.of(), book),
            scheduler,
            new FakeClock(),
            state,
            mock(BoardStop.class));
    doAnswer(
            _ -> {
              book.faulted("no tmux server");
              return null;
            })
        .doNothing()
        .when(job)
        .run();
    booking.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));

    work.getValue().run();

    assertThat(booking.summary(1_000).failing()).containsExactly("poll-reviews: no tmux server");

    work.getValue().run();

    assertThat(booking.summary(1_000).failing()).isEmpty();
  }

  @Test
  void summaryNamesJobThatBookedFailedAnswerWithTheFirstCauseOfItsRun() {
    JobFaultBook book = new JobFaultBook();
    JobScheduler booking =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job), List.of(), book),
            scheduler,
            new FakeClock(),
            state,
            mock(BoardStop.class));
    doAnswer(
            _ -> {
              book.faulted("glab exited 1: 403");
              book.faulted("glab exited 1: 500");
              return null;
            })
        .when(job)
        .run();
    booking.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));

    work.getValue().run();

    assertThat(booking.statuses(1_000))
        .singleElement()
        .extracting(JobScheduler.Status::lastError)
        .isEqualTo("glab exited 1: 403");
  }
}
