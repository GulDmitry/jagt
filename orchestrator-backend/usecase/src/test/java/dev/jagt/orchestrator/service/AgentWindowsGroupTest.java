package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAgentWindowsBuilder.agentWindows;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentWindowsGroupTest {

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();
  private StateService state;
  private AgentWindows windows;

  @BeforeEach
  void wiresTheWindowsOverAnEmptyState() throws IOException {
    state = stateService().withRoot(root).build();
    windows = agentWindows().overRoot(host, root, state);
  }

  @Test
  @Tag("scenario:session-host/two-projects-each-run-a-task")
  void groupsTheOpenedWindowUnderTheProjectOfItsTask() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of("alpha", root.toString(), TaskStatus.IN_PROGRESS).build());

    String session = windows.openTab("ABC-1", "ABC-1", null, root, LaunchMode.WORK, null);

    verify(host.tasks()).groupTaskWindow(session, "ABC-1", "alpha");
  }

  @Test
  @Tag("scenario:session-host/a-task-starts-over")
  void groupsTheRevivedWindowUnderTheProjectOfItsTask() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of("alpha", root.toString(), TaskStatus.IN_PROGRESS).build());

    windows.revive("jagt", "ABC-1", null, root);

    verify(host.tasks()).groupTaskWindow("jagt", "ABC-1", "alpha");
  }

  @Test
  @Tag("scenario:session-host/two-projects-each-run-a-task")
  void groupsNothingWhenTheTaskHasNoProject() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of(null, root.toString(), TaskStatus.IN_PROGRESS).build());

    windows.revive("jagt", "ABC-1", null, root);

    verify(host.tasks(), never()).groupTaskWindow(anyString(), anyString(), anyString());
  }
}
