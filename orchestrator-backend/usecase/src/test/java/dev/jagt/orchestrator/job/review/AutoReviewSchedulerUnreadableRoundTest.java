package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;
import static dev.jagt.orchestrator.job.review.TestAutoReviewSchedulerBuilder.autoReviewScheduler;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AutoReviewSchedulerUnreadableRoundTest {

  @TempDir private Path root;

  private StateService state;
  private AutoReviewScheduler scheduler;
  private ReviewSweepService sweep;
  private TaskState due;
  private TaskState closedOther;

  @BeforeEach
  void schedulerOverAnEmptyStateWithAutoReviewOn() {
    state = stateService().withRoot(root).build();
    sweep = mock(ReviewSweepService.class);
    ConfigService config = mock(ConfigService.class);
    TestAutoReviewSchedulerBuilder builder = autoReviewScheduler().withRoot(root);
    when(sweep.sweep(any())).thenReturn(builder.pendingSweep());
    when(config.load()).thenReturn(builder.enabledConfig());
    long now = new FakeClock().millis();
    due = builder.dueTask(now);
    scheduler = builder.build(state, config, sweep);
    closedOther = builder.closedOtherTask(now);
    when(sweep.sweep("ABC-1"))
        .thenReturn(
            new ReviewSweepService.SweepResult(
                ReviewSweepService.SweepResult.Kind.UNREADABLE, "error: read failed: http://mr/1"));
  }

  @Test
  void tapsTheHumanOnceForRoundNobodyCouldReadInsteadOfOnlyLoggingIt() {
    state.putTask("ABC-1", due);

    scheduler.run();
    state.updateTask("ABC-1", task -> task.withRound(r -> r.withLastPolledAt(0)));
    scheduler.run();

    verify(sweep, times(2)).sweep("ABC-1");
  }

  @Test
  void tapsTheHumanAtTheFirstUnreadableRound() {
    state.putTask("ABC-1", due);

    scheduler.run();

    assertThat(
            state.task("ABC-1").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.REVIEW_UNREAD))
        .isTrue();
  }

  @Test
  void tapsOnceForAnUnreadableRoundWhileAnotherTaskIsClosed() {
    state.putTask("ABC-1", due);
    state.putTask("ABC-2", closedOther);

    scheduler.run();
    state.updateTask("ABC-1", task -> task.withRound(r -> r.withLastPolledAt(0)));
    scheduler.run();

    assertThat(
            state.task("ABC-1").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.REVIEW_UNREAD))
        .isTrue();
  }

  @Test
  void tapsAgainForAnUnreadableRoundWhoseTaskWasClosedAndReopened() {
    state.putTask("ABC-1", due);
    scheduler.run();

    state.putTask(
        "ABC-1",
        pollingTask()
            .withStatus(TaskStatus.DONE)
            .withMrCreatedAt(due.round().mrCreatedAt())
            .build());
    scheduler.run();
    state.putTask(
        "ABC-1",
        pollingTask().withMrCreatedAt(due.round().mrCreatedAt()).withLastPolledAt(1).build());
    scheduler.run();

    assertThat(
            state.task("ABC-1").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.REVIEW_UNREAD))
        .isTrue();
  }

  @Test
  void tapsAgainForAnUnreadableRoundWhoseTaskWasRetiredAndCameBack() {
    state.putTask("ABC-1", due);
    scheduler.run();

    state.removeTask("ABC-1");
    scheduler.run();
    state.putTask("ABC-1", due);
    scheduler.run();

    assertThat(
            state.task("ABC-1").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.REVIEW_UNREAD))
        .isTrue();
  }
}
