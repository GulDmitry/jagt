package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YourMoveJobMasterModesTest {

  @TempDir private Path root;

  private FakeYourMoveWorld world;
  private StateService state;
  private Notifications notifications;
  private FakeClock clock;
  private YourMoveJob job;

  @BeforeEach
  void youWatchingAnEmptyState() throws IOException {
    world = new FakeYourMoveWorld(root);
    state = world.getState();
    notifications = world.getNotifications();
    clock = world.getClock();
    job = world.getJob();
  }

  @Nested
  class WhereTheMasterJudges {

    @BeforeEach
    void masterJudging() {
      job = world.configured(yourMoveJob().withMode("judge"));
    }

    @Test
    void staysQuietWhileTheMasterStillReadsTheHandBack() {
      state.putTask("ABC-1", yourMoveTask().build());
      job.run();
      state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

      job.run();
      clock.advance(Duration.ofSeconds(10));
      job.run();

      verifyNoInteractions(notifications);
    }
  }

  @Nested
  class WhereTheMasterActsAndKeepsNothingForYou {

    @BeforeEach
    void masterActing() {
      job = world.configured(yourMoveJob().withMode("act"));
    }

    @Test
    void staysQuietWhenTheMasterAttachesTheRepositoryBeforeTheRequestSettles() {
      state.putTask("ABC-1", yourMoveTask().withMessage("step 1").build());
      job.run();
      state.putTask(
          "ABC-1",
          yourMoveTask()
              .withMessage("needs the registry")
              .withReport(AgentReport.QUESTION)
              .withRepoRequest("registry")
              .build());
      job.run();
      clock.advance(Duration.ofSeconds(2));
      state.putTask("ABC-1", yourMoveTask().withMessage("repository added").build());

      job.run();
      clock.advance(Duration.ofSeconds(10));
      job.run();

      verifyNoInteractions(notifications);
    }
  }
}
