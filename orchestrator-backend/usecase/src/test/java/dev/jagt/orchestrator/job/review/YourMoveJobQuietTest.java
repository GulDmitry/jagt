package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YourMoveJobQuietTest {

  @TempDir private Path root;

  private StateService state;
  private Notifications notifications;
  private FakeClock clock;
  private YourMoveJob job;

  @BeforeEach
  void youWatchingAnEmptyState() throws IOException {
    state = stateService().withRoot(root).build();
    notifications = mock(Notifications.class);
    WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
    ConfigService configService = mock(ConfigService.class);
    clock = new FakeClock();
    TestYourMoveJobBuilder moves = yourMoveJob();
    when(configService.load()).thenReturn(moves.config());
    job = moves.build(state, notifications, worktreeChanges, configService, clock);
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
}
