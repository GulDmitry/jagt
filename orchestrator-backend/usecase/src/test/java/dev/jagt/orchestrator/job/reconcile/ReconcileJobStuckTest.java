package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.job.usage.TestRateLimitEndingBuilder.rateLimitEnding;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.Stuck;
import dev.jagt.orchestrator.job.StepClocks;
import dev.jagt.orchestrator.job.StuckLog;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReconcileJobStuckTest {

  @TempDir private Path root;

  @Test
  void recordsTheStuckReadingTheFactsFoundForItsTask() {
    StateService state = stateService().withRoot(root).build();
    Reconciliations flow = mock(Reconciliations.class);
    ConfigService config = mock(ConfigService.class);
    StuckLog stuckLog = mock(StuckLog.class);
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    Stuck stuck = new Stuck(Stuck.Reason.NO_CEILING, Stuck.NO_CEILING_NAME);
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(flow.reconcile(eq("ABC-42"), any(), any(), any()))
        .thenReturn(
            new Reconciliations.Reconciled(
                Optional.empty(), new Decision.Stay(), Optional.of(stuck)));
    ReconcileJob job =
        new ReconcileJob(
            flow,
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            mock(NewToShip.class),
            reconcileEffects(state)
                .build(
                    List.of(),
                    taskStops().withRoot(root).build(state, new FakeClock()),
                    rateLimitEnding(state).build(),
                    stuckLog));

    job.run("ABC-42", task);

    verify(stuckLog).recordOnce("ABC-42", task, stuck);
  }
}
