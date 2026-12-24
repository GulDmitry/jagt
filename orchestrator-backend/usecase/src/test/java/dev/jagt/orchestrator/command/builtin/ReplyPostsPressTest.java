package dev.jagt.orchestrator.command.builtin;

import static dev.jagt.orchestrator.service.review.TestRoundOpenedTaskBuilder.roundOpenedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplyPostsPressTest {

  private final StateService state = mock(StateService.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final ReplyPosts poster =
      new ReplyPosts(
          new ReviewDrafts(configService, mock(CodeHost.class)),
          mock(RequestNotes.class),
          configService,
          state);

  @Test
  void pressesPostSelectedAndNamesWhatWasRefused(@TempDir Path worktree) {
    TaskState task = roundOpenedTask(worktree).buildOnRequest();
    when(state.canonicalTaskId("ABC-1")).thenReturn("ABC-1");
    when(state.task("ABC-1")).thenReturn(Optional.of(task));

    assertThat(poster.press("ABC-1", "{\"21\":\"Done.\"}"))
        .isEqualTo("posted 0; not posted: note 21: no pending block answers that note");
  }

  @Test
  void refusesBodiesThatAreNotNoteToTextAndTasksThatAreNone(@TempDir Path worktree) {
    when(state.canonicalTaskId("ABC-1")).thenReturn("ABC-1");
    when(state.task("ABC-1")).thenReturn(Optional.of(roundOpenedTask(worktree).buildOnRequest()));
    when(state.canonicalTaskId("ABC-2")).thenReturn("ABC-2");
    when(state.task("ABC-2")).thenReturn(Optional.empty());

    assertThat(poster.press("ABC-1", "[1]")).contains("not a JSON object");
    assertThat(poster.press("ABC-2", "{}")).isEqualTo("no task `ABC-2`.");
  }
}
