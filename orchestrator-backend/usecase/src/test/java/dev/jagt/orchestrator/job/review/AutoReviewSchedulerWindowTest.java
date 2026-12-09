package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ToldOnce;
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
  private TaskState windowElapsed;
  private TaskState closedOther;
  private long now;

  @BeforeEach
  void schedulerOverAnEmptyStateWithAutoReviewOn() {
    FakeAutoReviewWorld world = new FakeAutoReviewWorld(root);
    state = world.getState();
    scheduler = world.getScheduler();
    sweep = world.getSweep();
    windowElapsed = world.getWindowElapsed();
    closedOther = world.getClosedOther();
    now = world.getNow();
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
