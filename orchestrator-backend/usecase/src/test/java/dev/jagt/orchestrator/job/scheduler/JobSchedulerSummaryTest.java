package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.Trigger;

class JobSchedulerSummaryTest {

  private final JobSchedulerWorldModel world = JobSchedulerWorldModel.of();

  @Test
  void summarisesTheSoonestRunOfAnythingUnattended() {
    when(world.job().every()).thenReturn(Duration.ofMinutes(1));
    BackgroundJob later = mock(BackgroundJob.class);
    when(later.id()).thenReturn("clean-recents");
    when(later.every()).thenReturn(Duration.ofHours(1));
    JobScheduler both = world.scheduling(world.job(), later);
    both.start();
    verify(world.scheduler(), times(2)).schedule(any(Runnable.class), world.trigger().capture());

    world.trigger().getAllValues().forEach(each -> each.nextExecution(world.ranAtOneSecond()));

    assertThat(both.summary(1_000)).isEqualTo(new JobScheduler.Summary(2, 61_000L, List.of()));
  }

  @Test
  void summaryNamesJobWhoseLastRunThrewAndItsCauseUntilItsNextCleanRun() {
    doThrow(new IllegalStateException("host unreachable")).when(world.job()).run();
    world.jobs().start();
    verify(world.scheduler()).schedule(world.work().capture(), any(Trigger.class));

    world.work().getValue().run();

    assertThat(world.jobs().summary(1_000).failing())
        .containsExactly("poll-reviews: java.lang.IllegalStateException: host unreachable");

    doReturn(JobOutcome.ran()).when(world.job()).run();
    world.work().getValue().run();

    assertThat(world.jobs().summary(1_000).failing()).isEmpty();
  }

  @Test
  void summaryNamesJobThatCaughtFailureItselfAndItsCauseUntilItsNextCleanRun() {
    JobFaultBook book = new JobFaultBook();
    JobScheduler booking = world.scheduling(new FakeClock(), book, world.job());
    doAnswer(
            _ -> {
              book.isolated(
                  "poll",
                  "skipped",
                  () -> {
                    throw new PortFailure("no tmux server");
                  });
              return JobOutcome.ran();
            })
        .doReturn(JobOutcome.ran())
        .when(world.job())
        .run();
    booking.start();
    verify(world.scheduler()).schedule(world.work().capture(), any(Trigger.class));

    world.work().getValue().run();

    assertThat(booking.summary(1_000).failing()).containsExactly("poll-reviews: no tmux server");

    world.work().getValue().run();

    assertThat(booking.summary(1_000).failing()).isEmpty();
  }

  @Test
  void summaryNamesJobThatBookedFailedAnswerWithTheFirstCauseOfItsRun() {
    JobFaultBook book = new JobFaultBook();
    JobScheduler booking = world.scheduling(new FakeClock(), book, world.job());
    Runnable forbidden =
        () -> {
          throw new PortFailure("glab exited 1: 403");
        };
    Runnable broken =
        () -> {
          throw new PortFailure("glab exited 1: 500");
        };
    doAnswer(
            _ -> {
              book.isolated("poll", "skipped", forbidden);
              book.isolated("poll", "skipped", broken);
              return JobOutcome.ran();
            })
        .when(world.job())
        .run();
    booking.start();
    verify(world.scheduler()).schedule(world.work().capture(), any(Trigger.class));

    world.work().getValue().run();

    assertThat(booking.statuses(1_000))
        .singleElement()
        .extracting(JobScheduler.Status::lastError)
        .isEqualTo("glab exited 1: 403");
  }
}
