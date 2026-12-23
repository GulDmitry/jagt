package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.job.StepClocks;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ReconcileJobHeldReadTest {

  @TempDir private Path root;

  @Test
  void leavesTaskStoppedOnVerifyReadToItsHeldRead() {
    Reconciliations flow = mock(Reconciliations.class);
    ConfigService config = mock(ConfigService.class);
    StepEffect effect = mock(StepEffect.class);
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .work(wb ->
                wb.stop(new TaskStop(TaskStop.Trigger.BASE_RED, 399_000_000, "Cannot find 'x'")))
            .build();
    ReconcileJob job =
        new ReconcileJob(
            flow,
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            mock(NewToShip.class),
            reconcileEffects(stateService().withRoot(root).build())
                .build(List.of(effect), mock(TaskStops.class)));

    job.run("ABC-42", task);

    verify(effect).held("ABC-42");
    verifyNoInteractions(flow);
  }

  static Stream<Arguments> stops() {
    return Stream.of(
        argumentSet("a red base the verify command can end", TaskStop.Trigger.BASE_RED, true),
        argumentSet(
            "a repeated failure only a lift ends", TaskStop.Trigger.UNCHANGED_FAILURE, false),
        argumentSet("rounds that resolve nothing", TaskStop.Trigger.ROUNDS, false));
  }

  @ParameterizedTest
  @MethodSource("stops")
  void watchesOnlyTheStopsItsHeldReadEnds(TaskStop.Trigger trigger, boolean admitted) {
    ConfigService config = mock(ConfigService.class);
    ReconcileJob job =
        new ReconcileJob(
            mock(Reconciliations.class),
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            mock(NewToShip.class),
            reconcileEffects(stateService().withRoot(root).build())
                .build(List.of(), mock(TaskStops.class)));
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .work(wb -> wb.stop(new TaskStop(trigger, 399_000_000, "Failed twice")))
            .build();

    assertThat(job.watch().admits(task)).isEqualTo(admitted);
  }
}
