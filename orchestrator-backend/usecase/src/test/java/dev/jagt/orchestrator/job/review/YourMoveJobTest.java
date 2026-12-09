package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YourMoveJobTest {

  @TempDir private Path root;

  private StateService state;
  private Notifications notifications;
  private FakeClock clock;
  private YourMoveJob job;

  @BeforeEach
  void youWatchingAnEmptyState() throws IOException {
    FakeYourMoveWorld world = new FakeYourMoveWorld(root);
    state = world.getState();
    notifications = world.getNotifications();
    clock = world.getClock();
    job = world.getJob();
  }

  @Test
  void tapsYouWhenSessionHandsRoundBackAndNoMasterReadsIt() {
    state.putTask("ABC-1", yourMoveTask().build());
    job.run();
    state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications)
        .send(
            argThat(
                sent -> "ABC-1".equals(sent.taskId()) && "review_pending".equals(sent.title())));
  }

  @Test
  void tapsYouWhenSessionStopsToAskWithoutLeavingTheStatusItWorkedIn() {
    state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withMessage("which uniqueness rule")
            .withReport(AgentReport.QUESTION)
            .build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications).send(argThat(sent -> "needs input".equals(sent.title())));
  }

  @Test
  void tapsYouOnceForMoveSeenOnManyTicks() {
    state.putTask("ABC-1", yourMoveTask().build());
    job.run();
    state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();
    job.run();
    job.run();

    verify(notifications, times(1)).send(any());
    verify(notifications).send(argThat(sent -> "ABC-1".equals(sent.taskId())));
  }

  @Test
  void staysQuietOnKeepAliveWhileTheSessionWorks() {
    state.putTask("ABC-1", yourMoveTask().withMessage("step 1").build());
    job.run();
    state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  void staysQuietAboutTaskAlreadyYoursWhenJagtStartsUp() {
    state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  void staysQuietAboutTaskThatLeftAndCameBackAlreadyYours() {
    state.putTask("ABC-1", yourMoveTask().build());
    job.run();
    state.removeTask("ABC-1");
    job.run();
    state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  void tapsYouWhenTheReviewApprovesTheRound() {
    state.putTask(
        "ABC-1", yourMoveTask().withStatus(TaskStatus.CI_POLLING).withMrUrl("http://mr/1").build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withStatus(TaskStatus.APPROVED)
            .withMrUrl("http://mr/1")
            .withPipelineStatus("success")
            .build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications)
        .send(argThat(sent -> "ABC-1".equals(sent.taskId()) && sent.body().contains("approved")));
  }

  @Test
  void tapsYouWhenTheChecksFailedAndTheRoundIsYoursToRelay() {
    state.putTask(
        "ABC-1", yourMoveTask().withStatus(TaskStatus.CI_POLLING).withMrUrl("http://mr/1").build());
    job.run();
    state.putTask(
        "ABC-1", yourMoveTask().withStatus(TaskStatus.CI_FAILED).withMrUrl("http://mr/1").build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications).send(argThat(sent -> "ci_failed".equals(sent.title())));
  }
}
