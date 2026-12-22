package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.job.StepClocks;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReconcileJobSilentTurnTest {

  @TempDir private Path root;

  @Test
  void sessionNudgedThatResumesAndFallsSilentAgainIsNudgedHandedOverAndStoppedByStaleAfter() {
    Clock clock = mock(Clock.class);
    ConfigService config = mock(ConfigService.class);
    TaskStops stops = mock(TaskStops.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    StateService state = stateService().withRoot(root).build();
    FakeStepEffect turn = new FakeStepEffect(new ProgressStep.SessionTurn());
    ReconcileJob job =
        new ReconcileJob(
            new Reconciliations(state, clock),
            new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()),
            config,
            mock(WorktreeChanges.class),
            reconcileEffects(state).build(List.of(turn), stops));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.beats(Map.of("SESSION_TURN", new StepBeat(0, 0, 0, 0, "1"))))
            .build());

    when(clock.millis()).thenReturn(360_000L);
    job.run("ABC-42", state.task("ABC-42").orElseThrow());
    state.putTask(
        "ABC-42",
        state
            .task("ABC-42")
            .orElseThrow()
            .withStanding(s -> s.withBeat("SESSION_TURN", new StepBeat(0, 420_000, 0, 0, "1"))));
    when(clock.millis()).thenReturn(780_000L);
    job.run("ABC-42", state.task("ABC-42").orElseThrow());
    when(clock.millis()).thenReturn(1_140_000L);
    job.run("ABC-42", state.task("ABC-42").orElseThrow());
    when(clock.millis()).thenReturn(1_500_000L);
    job.run("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(turn.ran()).containsExactly("retry ABC-42", "retry ABC-42", "restart ABC-42");
    verify(stops).stop(eq("ABC-42"), eq(TaskStop.Trigger.SILENT), any());
  }
}
