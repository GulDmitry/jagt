package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.job.StepClocks;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

class ReconcileJobTest {

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void asksTheTasksWorktreeWhetherItHoldsUnshippedWorkBeforeLandingStatus(boolean holdsWork) {
    Reconciliations flow = mock(Reconciliations.class);
    ConfigService config = mock(ConfigService.class);
    WorktreeChanges changes = mock(WorktreeChanges.class);
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(flow.reconcile(eq("ABC-42"), any(), any(), any()))
        .thenReturn(
            new Reconciliations.Reconciled(
                Optional.empty(), new Decision.Stay(), Optional.empty()));
    when(changes.anythingNewToShip(task)).thenReturn(holdsWork);
    ReconcileJob job =
        new ReconcileJob(
            flow,
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            changes,
            reconcileEffects(mock(StateService.class)).build(List.of(), mock(TaskStops.class)));

    job.run("ABC-42", task);

    ArgumentCaptor<BooleanSupplier> unshipped = ArgumentCaptor.forClass(BooleanSupplier.class);
    verify(flow).reconcile(eq("ABC-42"), any(), any(), unshipped.capture());
    assertThat(unshipped.getValue().getAsBoolean()).isEqualTo(holdsWork);
  }
}
