package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FreshStartsRestartTest {

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();

  @Test
  @Tag("scenario:server-environment/a-start-waits-for-memory")
  void startsTheSessionTheMemoryWaitHeldBackBeforeTheServerRestarted() throws Exception {
    var state = stateService().withRoot(root).build();
    var wired = sessionWorld().withRoot(root).build(state, host);
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
    state.reduce(
        "ABC-1",
        (reducer, task) ->
            reducer.books().marked(task, Turn.START_WAITS, "waits for memory: 2048 MB"));

    wired.freshStarts().startWaitingWhenFree("ABC-1");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
    assertThat(state.task("ABC-1").orElseThrow().work().turnOrNone().mark(Turn.START_WAITS))
        .isNull();
  }

  @Test
  @Tag("scenario:server-environment/a-start-waits-for-memory")
  void startsNothingForTheTaskWhereNoMemoryWaitIsStored() throws Exception {
    var state = stateService().withRoot(root).build();
    var wired = sessionWorld().withRoot(root).build(state, host);
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());

    wired.freshStarts().startWaitingWhenFree("ABC-1");

    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
  }
}
