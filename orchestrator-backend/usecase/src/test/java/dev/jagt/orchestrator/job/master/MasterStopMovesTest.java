package dev.jagt.orchestrator.job.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.StopLifts;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterStopMovesTest {

  private final MasterPress press = mock(MasterPress.class);
  private final MasterAnswers answers = mock(MasterAnswers.class);

  @TempDir private Path root;

  private StateService state;
  private MasterStopMoves moves;

  @BeforeEach
  void movesOverAnEmptyState() {
    state = stateService().withRoot(root).build();
    moves = new MasterStopMoves(press, answers, state, mock(StopLifts.class));
  }

  @Test
  void liftsTheStopWhereThePressIsNotRefused() {
    when(press.lift("ABC-1")).thenReturn(true);

    assertThat(moves.lift("ABC-1")).isTrue();
  }

  @Test
  void tellsTheSessionOfLiftedTaskWhatToDoDifferently() {
    TaskState lifted = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    state.putTask("ABC-1", lifted);
    when(answers.stopReturned(anyString(), any(), anyString())).thenReturn(true);

    boolean told = moves.returned("ABC-1", "split the change");

    assertThat(told).isTrue();
    verify(answers).stopReturned("ABC-1", lifted, "split the change");
  }

  @Test
  void tellsNothingToTaskWhoseStopStillStands() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.ROUNDS, 5, "verify sent 3 rounds")))
            .build());

    boolean told = moves.returned("ABC-1", "split the change");

    assertThat(told).isFalse();
    verify(answers, never()).stopReturned(anyString(), any(), anyString());
  }
}
