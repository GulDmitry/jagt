package dev.jagt.orchestrator.service.gate;

import static dev.jagt.orchestrator.job.checker.TestTaskReducerBuilder.taskReducer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.service.worktree.change.ProtectedPaths;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import java.util.List;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class GateRefusalsReadGateTest {

  private final StateService state = mock(StateService.class);
  private final GateRefusals refusals =
      new GateRefusals(
          state,
          new ToolGate(List.of()),
          new ProtectedPaths(mock(ConfigService.class)),
          new ShipModes(mock(ConfigService.class)));

  @Test
  void addsTheRefusedCallsToTheReadGateCountOfTheCanonicalTask() {
    when(state.canonicalTaskId("abc-1")).thenReturn("ABC-1");
    ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> change = ArgumentCaptor.captor();

    refusals.readGate("abc-1", 3);

    verify(state).reduce(eq("ABC-1"), change.capture());
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    assertThat(change.getValue().apply(taskReducer().build(), task).gate().refusals())
        .containsEntry(RefusalKind.READ_GATE, 3);
  }

  @Test
  void writesNothingWhenNoCallWasRefused() {
    refusals.readGate("ABC-1", 0);

    verify(state, never()).reduce(any(), any());
  }
}
