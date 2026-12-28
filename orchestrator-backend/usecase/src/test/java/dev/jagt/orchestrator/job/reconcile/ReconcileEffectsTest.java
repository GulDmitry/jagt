package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.job.reconcile.exhausted.ExhaustedRows;
import dev.jagt.orchestrator.job.usage.RateLimitEnding;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Work;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReconcileEffectsTest {

  @Test
  void rerunRunsTheEffectOfItsStep() {
    FakeStepEffect deploy = new FakeStepEffect(new ProgressStep.Deploy());
    ReconcileEffects effects =
        reconcileEffects(mock(StateService.class)).build(List.of(deploy), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Rerun(new ProgressStep.Deploy()), 0);

    assertThat(deploy.ran()).containsExactly("rerun ABC-42");
  }

  @Test
  void settleEndsTheSilenceStopOnceTheUsageLimitHasReset() {
    RateLimitEnding limit = mock(RateLimitEnding.class);
    ReconcileEffects effects =
        reconcileEffects(mock(StateService.class)).build(List.of(), mock(TaskStops.class), limit);

    effects.settle("ABC-42");

    verify(limit).endIfReset("ABC-42");
  }

  @Test
  void repeatRunsTheEffectOfItsStep() {
    FakeStepEffect verification = new FakeStepEffect(new ProgressStep.Verifying());
    ReconcileEffects effects =
        reconcileEffects(mock(StateService.class))
            .build(List.of(verification), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Repeat(new ProgressStep.Verifying()), 0);

    assertThat(verification.ran()).containsExactly("repeated ABC-42");
  }

  @Test
  void retryRunsTheEffectOfItsStep() {
    FakeStepEffect turn = new FakeStepEffect(new ProgressStep.SessionTurn());
    ReconcileEffects effects =
        reconcileEffects(mock(StateService.class)).build(List.of(turn), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Retry(new ProgressStep.SessionTurn()), 0);

    assertThat(turn.ran()).containsExactly("retry ABC-42");
  }

  @Test
  void restartRunsTheEffectOfItsStep() {
    FakeStepEffect turn = new FakeStepEffect(new ProgressStep.SessionTurn());
    ReconcileEffects effects =
        reconcileEffects(mock(StateService.class)).build(List.of(turn), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Restart(new ProgressStep.SessionTurn()), 0);

    assertThat(turn.ran()).containsExactly("restart ABC-42");
  }

  @Test
  void stopOfStepWithEffectIsWrittenByTaskStopsWithItsRowsEvidence() {
    TaskStops stops = mock(TaskStops.class);
    ReconcileEffects effects =
        reconcileEffects(mock(StateService.class))
            .build(List.of(new FakeStepEffect(new ProgressStep.SessionTurn())), stops);

    effects.apply(
        "ABC-42",
        new Decision.Stop(
            new ProgressStep.SessionTurn(),
            new TaskStop(TaskStop.Trigger.SILENT, 5L, "session silent")),
        0);

    verify(stops).stop("ABC-42", TaskStop.Trigger.SILENT, "session silent");
  }

  @Test
  void retryOfAnotherStepLeavesTheEffectAlone() {
    FakeStepEffect deploy = new FakeStepEffect(new ProgressStep.Deploy());
    ReconcileEffects effects =
        reconcileEffects(mock(StateService.class)).build(List.of(deploy), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Retry(new ProgressStep.SessionTurn()), 0);

    assertThat(deploy.ran()).isEmpty();
  }

  @Nested
  class OfStepWhoseSpentPolicyStoppedTheTask {

    private final TaskStop silent = new TaskStop(TaskStop.Trigger.SILENT, 5L, "session silent");
    private final TaskStops stops = mock(TaskStops.class);
    private final FakeLogCapture log = new FakeLogCapture(ExhaustedRows.class);

    @TempDir private Path dir;

    private StateService state;

    @BeforeEach
    void givenTheTaskStoppedSilent() {
      state = stateService().withRoot(dir).build();
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .work(work -> work.stop(silent))
              .build());
      when(stops.stop("ABC-42", TaskStop.Trigger.SILENT, "session silent"))
          .thenReturn(Optional.of(silent));
    }

    @AfterEach
    void detachTheLog() {
      log.close();
    }

    @Test
    void taskStuckPastItsPolicyLogsOneErrorAndMarksTheHeadOnceRestartIncluded() {
      Decision.Stop spent = new Decision.Stop(new ProgressStep.SessionTurn(), silent);
      List<StepEffect> turn = List.of(new FakeStepEffect(new ProgressStep.SessionTurn()));
      reconcileEffects(state).build(turn, stops).apply("ABC-42", spent, 0);

      reconcileEffects(state).build(turn, stops).apply("ABC-42", spent, 0);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> assertThat(event.getLevel().toString()).isEqualTo("ERROR"));
      assertThat(
              state.task("ABC-42").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.EXHAUSTED))
          .isTrue();
    }

    @Test
    void stopAnotherWriterOwedIsNeitherLoggedNorMarked() {
      TaskStop owed = new TaskStop(TaskStop.Trigger.MISS, 5L, "no case");
      when(stops.stop("ABC-42", TaskStop.Trigger.MISS, "no case")).thenReturn(Optional.of(owed));

      reconcileEffects(state)
          .build(List.of(new FakeStepEffect(new ProgressStep.JudgeRound())), stops)
          .apply("ABC-42", new Decision.Stop(new ProgressStep.JudgeRound(), owed), 0);

      assertThat(log.events()).isEmpty();
      assertThat(
              state.task("ABC-42").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.EXHAUSTED))
          .isFalse();
    }

    @Test
    void theMarkStaysWhileTheStopStands() {
      List<StepEffect> turn = List.of(new FakeStepEffect(new ProgressStep.SessionTurn()));
      ReconcileEffects effects = reconcileEffects(state).build(turn, stops);
      effects.apply("ABC-42", new Decision.Stop(new ProgressStep.SessionTurn(), silent), 0);

      effects.settle("ABC-42");

      assertThat(
              state.task("ABC-42").orElseThrow().round().toldOrNone().has(ToldOnce.Kind.EXHAUSTED))
          .isTrue();
    }

    @Test
    void theReadThatDisprovesItClearsTheMarkAndLogsNothing() {
      List<StepEffect> turn = List.of(new FakeStepEffect(new ProgressStep.SessionTurn()));
      ReconcileEffects effects = reconcileEffects(state).build(turn, stops);
      effects.apply("ABC-42", new Decision.Stop(new ProgressStep.SessionTurn(), silent), 0);
      state.updateTask("ABC-42", task -> task.withWork(Work::lifted));

      effects.settle("ABC-42");

      TaskState settled = state.task("ABC-42").orElseThrow();
      assertThat(settled.round().toldOrNone().has(ToldOnce.Kind.EXHAUSTED)).isFalse();
      assertThat(log.events()).hasSize(1);
    }
  }
}
