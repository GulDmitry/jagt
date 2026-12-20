package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YourMoveJobKeptPlansTest {

  @TempDir private Path root;

  private StateService state;
  private Notifications notifications;
  private FakeClock clock;
  private YourMoveJob job;

  @BeforeEach
  void youWatchingAnEmptyStateWhereYouKeptThePlans() throws IOException {
    state = stateService().withRoot(root).build();
    notifications = mock(Notifications.class);
    WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
    ConfigService configService = mock(ConfigService.class);
    clock = new FakeClock();
    TestYourMoveJobBuilder moves = yourMoveJob().withMode("act").withMine(List.of("plan"));
    when(configService.load()).thenReturn(moves.config());
    job = moves.build(state, notifications, worktreeChanges, configService, clock);
  }

  @Test
  void staysQuietWhileTheMasterReadsPlan() {
    state.putTask("ABC-1", yourMoveTask().build());
    job.run();
    state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.PLAN_PENDING).build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  void staysQuietWhenTheMasterAnswersQuestionBeforeItSettles() {
    state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withMessage("which uniqueness rule")
            .withReport(AgentReport.QUESTION)
            .build());
    job.run();
    clock.advance(Duration.ofSeconds(1));
    state.putTask("ABC-1", yourMoveTask().withMessage("master answered the question").build());
    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  void staysQuietWhileTheMasterAnswersQuestionThatOutlivesTheSettle() {
    state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withMessage("which uniqueness rule")
            .withReport(AgentReport.QUESTION)
            .build());
    job.run();
    clock.advance(Duration.ofSeconds(30));
    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  void tapsYouOnceTheMasterLeavesQuestionUnanswered() {
    state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withMessage("which uniqueness rule")
            .withReport(AgentReport.QUESTION)
            .build()
            .withWork(w ->
                w.withMaster(
                    Master.defaults().withUnanswered(Turn.digestOf("which uniqueness rule")))));
    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications, times(1)).send(argThat(sent -> "needs input".equals(sent.title())));
  }

  @Test
  void staysQuietWhenTheMasterDeploysAnApprovedTaskBeforeItSettles() {
    state.putTask(
        "ABC-1", yourMoveTask().withStatus(TaskStatus.CI_POLLING).withMrUrl("http://mr/1").build());
    job.run();
    state.putTask(
        "ABC-1", yourMoveTask().withStatus(TaskStatus.APPROVED).withMrUrl("http://mr/1").build());
    job.run();
    clock.advance(Duration.ofSeconds(1));
    state.putTask(
        "ABC-1", yourMoveTask().withStatus(TaskStatus.DEPLOYED).withMrUrl("http://mr/1").build());
    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }
}
