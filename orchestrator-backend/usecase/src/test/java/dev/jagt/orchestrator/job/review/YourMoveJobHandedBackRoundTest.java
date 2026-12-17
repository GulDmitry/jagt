package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class YourMoveJobHandedBackRoundTest {

  @TempDir private Path root;

  private StateService state;
  private Notifications notifications;
  private FakeClock clock;
  private String worktree;
  private YourMoveJob job;

  @BeforeEach
  void youWatchingAnEmptyState() throws IOException {
    state = stateService().withRoot(root).build();
    notifications = mock(Notifications.class);
    clock = new FakeClock();
    Files.createDirectories(root.resolve("wt"));
    worktree = root.resolve("wt").toString();
    WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
    ConfigService configService = mock(ConfigService.class);
    TestYourMoveJobBuilder moves = yourMoveJob();
    when(configService.load()).thenReturn(moves.config());
    job = moves.build(state, notifications, worktreeChanges, configService, clock);
    state.putTask("ABC-1", yourMoveTask().withWorktree(worktree).build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withWorktree(worktree)
            .withStatus(TaskStatus.REVIEW_PENDING)
            .withMessage("widget fixed")
            .build());
  }

  @Test
  void tellsYouAboutTheDraftedRepliesWaitingInTheWorktree() throws IOException {
    Files.writeString(root.resolve("wt/review_replies.md"), "to thread 1: done\n");

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    ArgumentCaptor<Notification> sent = ArgumentCaptor.forClass(Notification.class);
    verify(notifications).send(sent.capture());
    assertThat(sent.getValue().body())
        .containsOnlyOnce("drafted replies")
        .contains("review_replies.md");
  }

  @Test
  void tellsYouDraftedRepliesWaitWhereTheRoundChangedNoCode() throws IOException {
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withWorktree(worktree)
            .withStatus(TaskStatus.REVIEW_PENDING)
            .withReport(AgentReport.NO_CHANGES)
            .build());
    Files.writeString(root.resolve("wt/review_replies.md"), "to thread 1: done\n");

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    ArgumentCaptor<Notification> sent = ArgumentCaptor.forClass(Notification.class);
    verify(notifications).send(sent.capture());
    assertThat(sent.getValue().body()).contains("drafted replies wait");
  }

  @Test
  void tapsYouAgainWhenDraftedRepliesArriveUnderTheMoveYouWereToldOf() throws IOException {
    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();
    Files.writeString(root.resolve("wt/review_replies.md"), "to thread 1: done\n");

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications).send(argThat(sent -> sent.body().contains("review_replies.md")));
  }
}
