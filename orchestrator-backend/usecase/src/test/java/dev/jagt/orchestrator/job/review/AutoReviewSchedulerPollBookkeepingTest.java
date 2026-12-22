package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;
import static dev.jagt.orchestrator.job.review.TestAutoReviewSchedulerBuilder.autoReviewScheduler;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AutoReviewSchedulerPollBookkeepingTest {

  @TempDir private Path root;

  private StateService state;
  private AutoReviewScheduler scheduler;
  private ReviewSweepService sweep;
  private ConfigService config;
  private FakeJobFaults faults;
  private TaskState due;

  @BeforeEach
  void schedulerOverAnEmptyStateWithAutoReviewOn() {
    state = stateService().withRoot(root).build();
    sweep = mock(ReviewSweepService.class);
    config = mock(ConfigService.class);
    faults = new FakeJobFaults();
    TestAutoReviewSchedulerBuilder builder = autoReviewScheduler().withRoot(root);
    when(sweep.sweep(any())).thenReturn(builder.pendingSweep());
    when(config.load()).thenReturn(builder.enabledConfig());
    scheduler = builder.build(state, config, sweep, Runnable::run, new FakeClock(), faults);
    long now = new FakeClock().millis();
    due = builder.dueTask(now);
  }

  @ParameterizedTest
  @EnumSource(
      value = ToldOnce.Kind.class,
      names = {"REVIEW_WINDOW", "REVIEW_UNREAD"})
  void forgetsOnlyTheAutoReviewReminderOfTaskThatLeftPolling(ToldOnce.Kind reminder) {
    ToldOnce told = ToldOnce.none().with(reminder, "5").with(ToldOnce.Kind.EXHAUSTED, "9");
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
            .mrUrl("http://mr/1")
            .round(rb -> rb.autoReview(true).told(told))
            .build());

    scheduler.run();

    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().entries())
        .containsOnlyKeys(ToldOnce.Kind.EXHAUSTED);
  }

  @Test
  void stampsThePollAtTheInstantTheClockGave() {
    state.putTask(
        "ABC-1",
        pollingTask().withMrCreatedAt(999_998_200_000L).withLastPolledAt(999_998_200_000L).build());
    Clock clock = Clock.fixed(Instant.ofEpochMilli(1_000_000_000_000L), ZoneOffset.UTC);

    autoReviewScheduler()
        .withRoot(root)
        .build(state, config, sweep, Runnable::run, clock, faults)
        .run();

    assertThat(state.task("ABC-1").orElseThrow().round().lastPolledAt())
        .isEqualTo(1_000_000_000_000L);
  }

  @Test
  void submitsTaskOnceWhileItsEarlierPollIsStillRunning() {
    state.putTask("ABC-1", due);
    List<Runnable> queued = new ArrayList<>();
    AutoReviewScheduler queuing =
        autoReviewScheduler()
            .withRoot(root)
            .build(state, config, sweep, queued::add, new FakeClock(), faults);

    queuing.run();
    queuing.run();

    assertThat(queued).hasSize(1);
  }
}
