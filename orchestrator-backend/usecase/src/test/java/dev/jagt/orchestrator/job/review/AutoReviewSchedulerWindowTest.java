package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;
import static dev.jagt.orchestrator.job.review.TestAutoReviewSchedulerBuilder.autoReviewScheduler;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AutoReviewSchedulerWindowTest {

  @TempDir private Path root;

  private StateService state;
  private AutoReviewScheduler scheduler;
  private ReviewSweepService sweep;
  private long now;
  private TaskState windowElapsed;
  private TaskState closedOther;

  @BeforeEach
  void schedulerOverAnEmptyStateWithAutoReviewOn() {
    state = stateService().withRoot(root).build();
    sweep = mock(ReviewSweepService.class);
    ConfigService config = mock(ConfigService.class);
    TestAutoReviewSchedulerBuilder builder = autoReviewScheduler().withRoot(root);
    when(config.load()).thenReturn(builder.enabledConfig());
    when(sweep.sweep(any())).thenReturn(builder.pendingSweep());
    now = new FakeClock().millis();
    scheduler = builder.build(state, config, sweep);
    windowElapsed = builder.windowElapsedTask(now);
    closedOther = builder.closedOtherTask(now);
  }

  @Test
  void tapsTheHumanOncePerElapsedWindowInsteadOfPollingOn() {
    state.putTask("ABC-1", windowElapsed);

    scheduler.run();
    scheduler.run();

    verifyNoInteractions(sweep);
  }

  @Test
  void pingsAgainForTheNewWindowShippedRoundOpens() {
    state.putTask("ABC-1", windowElapsed);
    scheduler.run();

    state.putTask(
        "ABC-1", pollingTask().withMrCreatedAt(now - Duration.ofHours(26).toMillis()).build());
    scheduler.run();

    assertThat(
            state.task("ABC-1").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.REVIEW_WINDOW))
        .isTrue();
  }

  @Test
  void forgetsTheRemindersOfTaskThatWasRetiredWhileStillPolling() {
    state.putTask("ABC-1", windowElapsed);
    scheduler.run();

    state.removeTask("ABC-1");
    scheduler.run();
    state.putTask("ABC-1", windowElapsed);
    scheduler.run();

    assertThat(
            state.task("ABC-1").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.REVIEW_WINDOW))
        .isTrue();
  }

  @Test
  void pingsAgainForRoundWhoseTaskLeftAutoReviewAndCameBack() {
    state.putTask("ABC-1", windowElapsed);
    scheduler.run();

    state.putTask(
        "ABC-1",
        pollingTask()
            .withStatus(TaskStatus.DONE)
            .withMrCreatedAt(windowElapsed.round().mrCreatedAt())
            .build());
    scheduler.run();
    state.putTask("ABC-1", windowElapsed);
    scheduler.run();

    assertThat(
            state.task("ABC-1").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.REVIEW_WINDOW))
        .isTrue();
  }

  @Test
  void tapsOnceForAnElapsedWindowWhileAnotherTaskIsClosed() {
    state.putTask("ABC-1", windowElapsed);
    state.putTask("ABC-2", closedOther);

    scheduler.run();
    scheduler.run();

    assertThat(
            state.task("ABC-1").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.REVIEW_WINDOW))
        .isTrue();
  }
}
