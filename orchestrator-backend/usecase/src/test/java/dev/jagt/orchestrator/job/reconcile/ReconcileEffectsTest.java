package dev.jagt.orchestrator.job.reconcile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.Reconciler.Decision;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReconcileEffectsTest {

  @Test
  void rerunRunsTheEffectOfItsStep() {
    FakeStepEffect deploy = new FakeStepEffect(new ProgressStep.Deploy());
    ReconcileEffects effects = new ReconcileEffects(List.of(deploy), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Rerun(new ProgressStep.Deploy()));

    assertThat(deploy.ran()).containsExactly("rerun ABC-42");
  }

  @Test
  void retryRunsTheEffectOfItsStep() {
    FakeStepEffect turn = new FakeStepEffect(new ProgressStep.SessionTurn());
    ReconcileEffects effects = new ReconcileEffects(List.of(turn), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Retry(new ProgressStep.SessionTurn()));

    assertThat(turn.ran()).containsExactly("retry ABC-42");
  }

  @Test
  void restartRunsTheEffectOfItsStep() {
    FakeStepEffect turn = new FakeStepEffect(new ProgressStep.SessionTurn());
    ReconcileEffects effects = new ReconcileEffects(List.of(turn), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Restart(new ProgressStep.SessionTurn()));

    assertThat(turn.ran()).containsExactly("restart ABC-42");
  }

  @Test
  void stopOfStepWithEffectIsWrittenByTaskStopsWithItsRowsEvidence() {
    TaskStops stops = mock(TaskStops.class);
    ReconcileEffects effects =
        new ReconcileEffects(List.of(new FakeStepEffect(new ProgressStep.SessionTurn())), stops);

    effects.apply(
        "ABC-42",
        new Decision.Stop(
            new ProgressStep.SessionTurn(),
            new TaskStop(TaskStop.Trigger.SILENT, 5L, "session silent")));

    verify(stops).stop("ABC-42", TaskStop.Trigger.SILENT, "session silent");
  }

  @Test
  void retryOfAnotherStepLeavesTheEffectAlone() {
    FakeStepEffect deploy = new FakeStepEffect(new ProgressStep.Deploy());
    ReconcileEffects effects = new ReconcileEffects(List.of(deploy), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Retry(new ProgressStep.SessionTurn()));

    assertThat(deploy.ran()).isEmpty();
  }
}
