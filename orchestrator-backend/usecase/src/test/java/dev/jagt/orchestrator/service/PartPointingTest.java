package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PartPointingTest {

  @TempDir private Path root;

  private final AgentWindows windows = mock(AgentWindows.class);
  private final WindowInput input = mock(WindowInput.class);
  private final PartRun endpoint = PartRun.declared("p1", "proj", "the endpoint", List.of());
  private final PartRun page = PartRun.declared("p2", "proj", "the page", List.of());
  private PartPointing pointing;

  @BeforeEach
  void holdsTwoPartsWhereOnlyTheFirstWindowRuns() {
    TaskState task =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .build()
            .withGate(g -> g.withParts(List.of(endpoint, page)));
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", task);
    when(windows.session("ABC-42")).thenReturn("jagt");
    when(windows.running("jagt", "ABC-42~p1")).thenReturn(true);
    when(input.nudgeTaskWindow(eq("jagt"), eq("ABC-42~p1"), any())).thenReturn(true);
    pointing = new PartPointing(state, windows, input);
  }

  @Test
  void namesTheBriefFileOfTheRunningPartOnceAndLeavesTheOtherWindowBe() {
    pointing.point("ABC-42");
    pointing.point("ABC-42");

    verify(input, times(1))
        .nudgeTaskWindow(eq("jagt"), eq("ABC-42~p1"), contains("task_context-p1.md"));
    verify(input, never()).nudgeTaskWindow(any(), eq("ABC-42~p2"), any());
  }

  @Test
  void namesTheBriefFileAgainOnceTheWindowWasOpenedOver() {
    pointing.point("ABC-42");

    pointing.forget("ABC-42~p1");
    pointing.point("ABC-42");

    verify(input, times(2)).nudgeTaskWindow(eq("jagt"), eq("ABC-42~p1"), any());
  }
}
