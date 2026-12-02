package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.service.worktree.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.time.Duration;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

class ReconcileJobTest {

  private final FlowReports flow = mock(FlowReports.class);
  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final ReconcileJob job =
      new ReconcileJob(flow, OrchestratorProperties.defaults(), changes);

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void asksTheTasksWorktreeWhetherItHoldsUnshippedWorkBeforeLandingStatus(boolean holdsWork) {
    TaskState task = TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    when(flow.tick(eq("ABC-42"), any(Duration.class), any())).thenReturn(Optional.empty());
    when(changes.anythingNewToShip(task)).thenReturn(holdsWork);

    job.run("ABC-42", task);

    ArgumentCaptor<BooleanSupplier> unshipped = ArgumentCaptor.forClass(BooleanSupplier.class);
    verify(flow).tick(eq("ABC-42"), any(Duration.class), unshipped.capture());
    assertThat(unshipped.getValue().getAsBoolean()).isEqualTo(holdsWork);
    verify(changes).anythingNewToShip(task);
  }
}
