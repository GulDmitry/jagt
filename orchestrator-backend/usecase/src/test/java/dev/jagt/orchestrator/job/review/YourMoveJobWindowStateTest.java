package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YourMoveJobWindowStateTest {

  @TempDir private Path root;

  @Test
  @Tag("scenario:session-host/a-task-s-state-is-reported")
  void reportsEachTasksStatusLabelAndOwnerToItsWindow() throws IOException {
    StateService state = stateService().withRoot(root).build();
    TaskWindows windows = mock(TaskWindows.class);
    when(windows.sessionName(null)).thenReturn("jagt");
    ConfigService configService = mock(ConfigService.class);
    TestYourMoveJobBuilder moves = yourMoveJob();
    when(configService.load()).thenReturn(moves.config());
    YourMoveJob job =
        moves.build(
            state,
            mock(Notifications.class),
            mock(WorktreeChanges.class),
            configService,
            new FakeClock(),
            windows);
    state.putTask("ABC-1", yourMoveTask().build());
    state.putTask("XYZ-2", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

    job.run();

    verify(windows).reportTaskState("jagt", "ABC-1", "agent working", "agent");
    verify(windows).reportTaskState("jagt", "XYZ-2", "not shipped", "you");
  }
}
