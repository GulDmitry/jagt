package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FreshStartsWithholdingTest {

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();
  private FreshStarts freshStarts;
  private TaskState task;

  @BeforeEach
  void aTaskInProgressOverAnEmptyStateFile() throws Exception {
    StateService state = stateService().withRoot(root).build();
    freshStarts = sessionWorld().withRoot(root).build(state, host).freshStarts();
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    task = state.task("ABC-1").orElseThrow();
  }

  @Test
  void secondFreshStartForTheContextLimitWithinOneMinuteIsWithheld() {
    String cause = FreshReason.CONTEXT_LIMIT.cause();
    freshStarts.startFresh("ABC-1", task, cause, null);

    boolean second = freshStarts.startFresh("ABC-1", task, cause, null);

    assertThat(second).isFalse();
    verify(host.tasks(), times(1))
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
  }
}
