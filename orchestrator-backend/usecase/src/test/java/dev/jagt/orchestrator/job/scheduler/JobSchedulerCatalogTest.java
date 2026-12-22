package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.ScheduledJob;
import dev.jagt.orchestrator.port.PortFailure;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class JobSchedulerCatalogTest {

  private final JobSchedulerWorldModel world = JobSchedulerWorldModel.of();

  @ParameterizedTest
  @CsvSource({
    "TASKS,your tasks",
    "ARBITER,the arbiter",
    "TRACKER,the tracker",
    "HOUSEKEEPING,housekeeping"
  })
  void reportsWhomJobWorksForByTheLabelOfWhatItDeclares(ScheduledJob.Serves serves, String label) {
    when(world.job().serves()).thenReturn(serves);

    assertThat(world.jobs().statuses(1_000))
        .singleElement()
        .extracting(JobScheduler.Status::serves)
        .isEqualTo(label);
  }

  @Test
  void refusesTwoJobsDeclaringTheSameId() {
    BackgroundJob second = mock(BackgroundJob.class);
    when(second.id()).thenReturn("poll-reviews");

    assertThatThrownBy(() -> world.scheduling(world.job(), second))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Two jobs declare the id 'poll-reviews'");
  }

  @Test
  void refusesToStartWithJobThatNamesItselfNothing() {
    BackgroundJob nameless = mock(BackgroundJob.class);
    when(nameless.id()).thenReturn(" ");

    assertThatThrownBy(() -> world.scheduling(nameless))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("declares no id");
  }

  @Test
  void reportsJobThatHasNeverRunAsSuch() {
    when(world.job().describe()).thenReturn("reads open review requests");
    when(world.job().every()).thenReturn(Duration.ofMinutes(1));

    assertThat(world.jobs().statuses(1_000))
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
    when(world.job().every()).thenThrow(new PortFailure("config unreadable"));
    world.jobs().start();
    verify(world.scheduler()).schedule(any(Runnable.class), world.trigger().capture());

    Instant next = world.trigger().getValue().nextExecution(world.ranAtOneSecond());

    assertThat(next).isEqualTo(Instant.ofEpochMilli(2_000));
    assertThat(world.jobs().statuses(1_000))
        .singleElement()
        .extracting(JobScheduler.Status::lastError)
        .isEqualTo("dev.jagt.orchestrator.port.PortFailure: config unreadable");
  }

  @Test
  void reportsJobThatCannotSayHowOftenItWantsToRunAlongsideTheRest() {
    when(world.job().every()).thenThrow(new PortFailure("config unreadable"));
    BackgroundJob healthy = mock(BackgroundJob.class);
    when(healthy.id()).thenReturn("clean-recents");
    when(healthy.every()).thenReturn(Duration.ofHours(1));
    JobScheduler both = world.scheduling(world.job(), healthy);

    assertThat(both.statuses(1_000))
        .extracting(JobScheduler.Status::id, JobScheduler.Status::every)
        .containsExactly(tuple("poll-reviews", null), tuple("clean-recents", Duration.ofHours(1)));
  }
}
