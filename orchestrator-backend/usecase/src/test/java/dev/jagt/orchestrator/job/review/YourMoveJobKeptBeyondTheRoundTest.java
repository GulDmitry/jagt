package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.master.TestMasterReviewBuilder.bareMasterReview;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YourMoveJobKeptBeyondTheRoundTest {

  @TempDir private Path root;

  private WorktreeChanges worktreeChanges;
  private StateService state;
  private Notifications notifications;
  private FakeClock clock;
  private String worktree;

  @BeforeEach
  void youWatchingAnEmptyState() throws IOException {
    state = stateService().withRoot(root).build();
    notifications = mock(Notifications.class);
    worktreeChanges = mock(WorktreeChanges.class);
    clock = new FakeClock();
    Files.createDirectories(root.resolve("wt"));
    worktree = root.resolve("wt").toString();
  }

  @Test
  void tapsYouOnceForAnApprovedTaskWhenYouKeptTheDeploy() {
    TestYourMoveJobBuilder moves =
        yourMoveJob().withMode("act").withMine(List.of("deploy", "revert"));
    YourMoveJob job =
        moves.build(
            state,
            notifications,
            worktreeChanges,
            new TestFixedConfigServiceBuilder(moves.config()).build(),
            clock);
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withWorktree(worktree)
            .withStatus(TaskStatus.CI_POLLING)
            .withMrUrl("http://mr/1")
            .build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withWorktree(worktree)
            .withStatus(TaskStatus.APPROVED)
            .withMrUrl("http://mr/1")
            .withPipelineStatus("success")
            .build());
    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();
    job.run();

    verify(notifications, times(1)).send(argThat(sent -> "approved".equals(sent.title())));
  }

  @Test
  void namesTheDraftedRepliesWhenShipTheMasterMadeLeftThemForYou() throws IOException {
    TestYourMoveJobBuilder moves = yourMoveJob().withMode("act").withMine(List.of("reply", "ship"));
    YourMoveJob job =
        moves.build(
            state,
            notifications,
            worktreeChanges,
            new TestFixedConfigServiceBuilder(moves.config()).build(),
            clock);
    Files.writeString(root.resolve("wt/review_replies.md"), "to thread 1: done\n");
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withWorktree(worktree)
            .withStatus(TaskStatus.REVIEW_PENDING)
            .withMrUrl("http://mr/1")
            .build());
    job.run();
    TaskState drafted = state.task("ABC-1").orElseThrow();
    new MasterReview(new ReviewSeal(state))
        .write(
            "ABC-1",
            drafted,
            bareMasterReview().withRound(drafted.standing().statusSince()).build(),
            "");

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications).send(argThat(sent -> sent.body().contains("review_replies.md")));
  }

  @Test
  void tapsYouOnceForRepositoryRequestYouKeptTheAttachingOf() {
    TestYourMoveJobBuilder moves = yourMoveJob().withMode("act").withMine(List.of("repo"));
    YourMoveJob job =
        moves.build(
            state,
            notifications,
            worktreeChanges,
            new TestFixedConfigServiceBuilder(moves.config()).build(),
            clock);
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
    clock.advance(Duration.ofSeconds(10));
    job.run();
    job.run();

    verify(notifications, times(1))
        .send(
            argThat(sent ->
                "needs input".equals(sent.title()) && sent.body().contains("another repository")));
  }

  @Test
  void tapsYouOnceForQuestionWhenYouKeptAnswering() {
    TestYourMoveJobBuilder moves = yourMoveJob().withMode("act").withMine(List.of("answer"));
    YourMoveJob job =
        moves.build(
            state,
            notifications,
            worktreeChanges,
            new TestFixedConfigServiceBuilder(moves.config()).build(),
            clock);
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
    job.run();

    verify(notifications, times(1)).send(argThat(sent -> "needs input".equals(sent.title())));
  }
}
