package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.master.TestMasterReviewBuilder.bareMasterReview;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class YourMoveJobKeptMovesTest {

  @TempDir private Path root;

  private WorktreeChanges worktreeChanges;
  private ConfigService configService;
  private StateService state;
  private Notifications notifications;
  private FakeClock clock;
  private MasterReview reviews;
  private String worktree;

  @BeforeEach
  void youWatchingAnEmptyState() throws IOException {
    state = stateService().withRoot(root).build();
    notifications = mock(Notifications.class);
    worktreeChanges = mock(WorktreeChanges.class);
    configService = mock(ConfigService.class);
    clock = new FakeClock();
    reviews = new MasterReview(new ReviewSeal(state));
    Files.createDirectories(root.resolve("wt"));
    worktree = root.resolve("wt").toString();
  }

  @ParameterizedTest
  @CsvSource({"plan, PLAN_PENDING, plan_pending", "ship, REVIEW_PENDING, review_pending"})
  void tapsYouOnceTheMastersReadyVerdictLeavesTheRoundToYouWhenYouKeptItsMove(
      String kept, TaskStatus status, String title) {
    TestYourMoveJobBuilder keeping = yourMoveJob().withMode("act").withMine(List.of(kept));
    when(configService.load()).thenReturn(keeping.config());
    YourMoveJob job = keeping.build(state, notifications, worktreeChanges, configService, clock);
    state.putTask("ABC-1", yourMoveTask().withWorktree(worktree).withStatus(status).build());
    job.run();
    TaskState judged = state.task("ABC-1").orElseThrow();
    reviews.write(
        "ABC-1", judged, bareMasterReview().withRound(judged.standing().statusSince()).build(), "");

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();
    job.run();

    verify(notifications, times(1))
        .send(argThat(sent -> "ABC-1".equals(sent.taskId()) && title.equals(sent.title())));
  }

  @ParameterizedTest
  @CsvSource({
    "plan, REVIEW_PENDING, SHIPPING",
    "reply, PLAN_PENDING, IN_PROGRESS",
    "plan, PLAN_PENDING, IN_PROGRESS"
  })
  void neverTapsYouForRoundTheMasterMovesOnBeforeTheMoveSettles(
      String kept, TaskStatus judgedAt, TaskStatus movedTo) {
    TestYourMoveJobBuilder keeping = yourMoveJob().withMode("act").withMine(List.of(kept));
    when(configService.load()).thenReturn(keeping.config());
    YourMoveJob job = keeping.build(state, notifications, worktreeChanges, configService, clock);
    state.putTask("ABC-1", yourMoveTask().withWorktree(worktree).withStatus(judgedAt).build());
    job.run();
    TaskState judged = state.task("ABC-1").orElseThrow();
    reviews.write(
        "ABC-1", judged, bareMasterReview().withRound(judged.standing().statusSince()).build(), "");

    job.run();
    clock.advance(Duration.ofSeconds(1));
    state.putTask("ABC-1", yourMoveTask().withWorktree(worktree).withStatus(movedTo).build());
    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }
}
