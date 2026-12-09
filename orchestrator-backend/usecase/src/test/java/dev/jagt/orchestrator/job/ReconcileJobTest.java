package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.job.reconcile.FakeStepEffect;
import dev.jagt.orchestrator.job.reconcile.ReconcileEffects;
import dev.jagt.orchestrator.job.reconcile.StepClocks;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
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
        .thenReturn(new Reconciliations.Reconciled(Optional.empty(), new Decision.Stay()));
    when(changes.anythingNewToShip(task)).thenReturn(holdsWork);
    ReconcileJob job =
        new ReconcileJob(
            flow,
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            changes,
            new ReconcileEffects(List.of(), mock(TaskStops.class)));

    job.run("ABC-42", task);

    ArgumentCaptor<BooleanSupplier> unshipped = ArgumentCaptor.forClass(BooleanSupplier.class);
    verify(flow).reconcile(eq("ABC-42"), any(), any(), unshipped.capture());
    assertThat(unshipped.getValue().getAsBoolean()).isEqualTo(holdsWork);
  }

  static Stream<Decision> decisionsOfOneStep() {
    ProgressStep turn = new ProgressStep.SessionTurn();
    return Stream.of(
        new Decision.Rerun(turn),
        new Decision.Retry(turn),
        new Decision.Restart(turn),
        new Decision.Stop(
            turn, new TaskStop(TaskStop.Trigger.UNDELIVERED, 5L, "a step never landed")));
  }

  @ParameterizedTest
  @MethodSource("decisionsOfOneStep")
  void decisionForStepWithNoEffectChangesNothing(Decision decision) {
    Reconciliations flow = mock(Reconciliations.class);
    ConfigService config = mock(ConfigService.class);
    WorktreeChanges changes = mock(WorktreeChanges.class);
    TaskStops stops = mock(TaskStops.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(flow.reconcile(eq("ABC-42"), any(), any(), any()))
        .thenReturn(new Reconciliations.Reconciled(Optional.empty(), decision));
    ReconcileJob job =
        new ReconcileJob(
            flow,
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            changes,
            new ReconcileEffects(List.of(), stops));

    job.run("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    verifyNoInteractions(stops);
  }

  @Test
  void decidedRetryRunsTheEffectOfItsStep() {
    Reconciliations flow = mock(Reconciliations.class);
    ConfigService config = mock(ConfigService.class);
    FakeStepEffect turn = new FakeStepEffect(new ProgressStep.SessionTurn());
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(flow.reconcile(eq("ABC-42"), any(), any(), any()))
        .thenReturn(
            new Reconciliations.Reconciled(
                Optional.empty(), new Decision.Retry(new ProgressStep.SessionTurn())));
    ReconcileJob job =
        new ReconcileJob(
            flow,
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            mock(WorktreeChanges.class),
            new ReconcileEffects(List.of(turn), mock(TaskStops.class)));

    job.run("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    assertThat(turn.ran()).containsExactly("retry ABC-42");
  }
}
