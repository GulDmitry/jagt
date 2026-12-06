package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.Reconciler;
import dev.jagt.orchestrator.job.reconcile.FakeStepEffect;
import dev.jagt.orchestrator.job.reconcile.ReconcileEffects;
import dev.jagt.orchestrator.job.reconcile.StepClocks;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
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
    FlowReports flow = mock(FlowReports.class);
    ConfigService config = mock(ConfigService.class);
    WorktreeChanges changes = mock(WorktreeChanges.class);
    TaskState task = TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(flow.reconcile(eq("ABC-42"), any(), any(), any()))
        .thenReturn(new FlowReports.Reconciled(Optional.empty(), new Reconciler.Decision.Stay()));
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

  static Stream<Reconciler.Decision> decisionsOfOneStep() {
    ProgressStep turn = new ProgressStep.SessionTurn();
    return Stream.of(
        new Reconciler.Decision.Rerun(turn),
        new Reconciler.Decision.Retry(turn),
        new Reconciler.Decision.Restart(turn),
        new Reconciler.Decision.Stop(
            turn, new TaskStop(TaskStop.Trigger.UNDELIVERED, 5L, "a step never landed")));
  }

  @ParameterizedTest
  @MethodSource("decisionsOfOneStep")
  void decisionForStepWithNoEffectChangesNothing(Reconciler.Decision decision) {
    FlowReports flow = mock(FlowReports.class);
    ConfigService config = mock(ConfigService.class);
    WorktreeChanges changes = mock(WorktreeChanges.class);
    TaskStops stops = mock(TaskStops.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(flow.reconcile(eq("ABC-42"), any(), any(), any()))
        .thenReturn(new FlowReports.Reconciled(Optional.empty(), decision));
    ReconcileJob job =
        new ReconcileJob(
            flow,
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            changes,
            new ReconcileEffects(List.of(), stops));

    job.run("ABC-42", TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    verifyNoInteractions(stops);
  }

  @Test
  void decidedRetryRunsTheEffectOfItsStep() {
    FlowReports flow = mock(FlowReports.class);
    ConfigService config = mock(ConfigService.class);
    FakeStepEffect turn = new FakeStepEffect(new ProgressStep.SessionTurn());
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(flow.reconcile(eq("ABC-42"), any(), any(), any()))
        .thenReturn(
            new FlowReports.Reconciled(
                Optional.empty(), new Reconciler.Decision.Retry(new ProgressStep.SessionTurn())));
    ReconcileJob job =
        new ReconcileJob(
            flow,
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            mock(WorktreeChanges.class),
            new ReconcileEffects(List.of(turn), mock(TaskStops.class)));

    job.run("ABC-42", TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    assertThat(turn.ran()).containsExactly("retry ABC-42");
  }
}
