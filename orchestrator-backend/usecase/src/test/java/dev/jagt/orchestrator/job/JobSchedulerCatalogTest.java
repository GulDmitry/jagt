package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.SimpleTriggerContext;

class JobSchedulerCatalogTest {

  private final BackgroundJob job = mock(BackgroundJob.class);
  private final TaskScheduler scheduler = mock(TaskScheduler.class);
  private final StateService state = mock(StateService.class);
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

  @ParameterizedTest
  @CsvSource({
    "TASKS,your tasks",
    "ARBITER,the arbiter",
    "TRACKER,the tracker",
    "HOUSEKEEPING,housekeeping"
  })
  void reportsWhomJobWorksForByTheLabelOfWhatItDeclares(BackgroundJob.Serves serves, String label) {
    when(job.serves()).thenReturn(serves);

    assertThat(jobs.statuses(1_000))
        .singleElement()
        .extracting(JobScheduler.Status::serves)
        .isEqualTo(label);
  }

  @Test
  void refusesTwoJobsDeclaringTheSameId() {
    BackgroundJob second = mock(BackgroundJob.class);
    when(second.id()).thenReturn("poll-reviews");

    assertThatThrownBy(() ->
            new JobScheduler(
                new JobScheduler.Catalog(List.of(job, second), List.of(), new JobFaultBook()),
                scheduler,
                new FakeClock(),
                state,
                mock(BoardStop.class)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Two jobs declare the id 'poll-reviews'");
  }

  @Test
  void refusesToStartWithJobThatNamesItselfNothing() {
    BackgroundJob nameless = mock(BackgroundJob.class);
    when(nameless.id()).thenReturn(" ");

    assertThatThrownBy(() ->
            new JobScheduler(
                new JobScheduler.Catalog(List.of(nameless), List.of(), new JobFaultBook()),
                scheduler,
                new FakeClock(),
                state,
                mock(BoardStop.class)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("declares no id");
  }

  @Test
  void reportsJobThatHasNeverRunAsSuch() {
    when(job.describe()).thenReturn("reads open review requests");
    when(job.every()).thenReturn(Duration.ofMinutes(1));

    assertThat(jobs.statuses(1_000))
        .extracting(
            JobScheduler.Status::id,
            JobScheduler.Status::describe,
            JobScheduler.Status::every,
            JobScheduler.Status::lastStartedAt,
            JobScheduler.Status::lastError,
            JobScheduler.Status::running)
        .containsExactly(
            tuple(
                "poll-reviews",
                "reads open review requests",
                Duration.ofMinutes(1),
                null,
                null,
                false));
  }

  @Test
  void retriesJobThatCouldNotSayHowOftenItWantsToRunOneSecondAfterItsStart() {
    when(job.every()).thenThrow(new IllegalStateException("config unreadable"));
    jobs.start();
    verify(scheduler).schedule(any(Runnable.class), trigger.capture());

    Instant next = trigger.getValue().nextExecution(ranAtOneSecond);

    assertThat(next).isEqualTo(Instant.ofEpochMilli(2_000));
    assertThat(jobs.statuses(1_000))
        .singleElement()
        .extracting(JobScheduler.Status::lastError)
        .isEqualTo("java.lang.IllegalStateException: config unreadable");
  }

  @Test
  void reportsJobThatCannotSayHowOftenItWantsToRunAlongsideTheRest() {
    when(job.every()).thenThrow(new IllegalStateException("config unreadable"));
    BackgroundJob healthy = mock(BackgroundJob.class);
    when(healthy.id()).thenReturn("clean-recents");
    when(healthy.every()).thenReturn(Duration.ofHours(1));
    JobScheduler both =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job, healthy), List.of(), new JobFaultBook()),
            scheduler,
            new FakeClock(),
            state,
            mock(BoardStop.class));

    assertThat(both.statuses(1_000))
        .extracting(JobScheduler.Status::id, JobScheduler.Status::every)
        .containsExactly(tuple("poll-reviews", null), tuple("clean-recents", Duration.ofHours(1)));
  }
}
