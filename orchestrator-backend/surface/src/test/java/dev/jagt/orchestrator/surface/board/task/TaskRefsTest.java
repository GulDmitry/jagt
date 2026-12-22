package dev.jagt.orchestrator.surface.board.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TaskRefsTest {

  private final StateService state = mock(StateService.class);
  private final TaskRefs refs = new TaskRefs(state);

  @Test
  void namesTheTaskByItsKeyAndAliasWhenGivenTheAlias() {
    when(state.canonicalTaskId("p3")).thenReturn("ABC-42");
    when(state.task("ABC-42"))
        .thenReturn(
            Optional.of(
                TaskStateBuilder.of("alpha", "/wt", TaskStatus.IN_PROGRESS)
                    .ticket(ticket -> ticket.alias("p3"))
                    .build()));

    assertThat(refs.of("p3")).isEqualTo(new TaskRefs.Ref("ABC-42", "p3"));
  }

  @Test
  void leavesTheAliasEmptyWhenTheTaskHasNone() {
    when(state.canonicalTaskId("ABC-42")).thenReturn("ABC-42");
    when(state.task("ABC-42"))
        .thenReturn(
            Optional.of(TaskStateBuilder.of("alpha", "/wt", TaskStatus.IN_PROGRESS).build()));

    assertThat(refs.of("ABC-42")).isEqualTo(new TaskRefs.Ref("ABC-42", ""));
  }
}
