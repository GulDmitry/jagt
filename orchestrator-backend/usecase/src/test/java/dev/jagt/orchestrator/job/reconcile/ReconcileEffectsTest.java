package dev.jagt.orchestrator.job.reconcile;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.Reconciler.Decision;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReconcileEffectsTest {

  @Test
  void rerunRunsTheEffectOfItsStep() {
    StepEffect deploy = mock(StepEffect.class);
    when(deploy.step()).thenReturn(new ProgressStep.Deploy());
    ReconcileEffects effects = new ReconcileEffects(List.of(deploy), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Rerun(new ProgressStep.Deploy()));

    verify(deploy).rerun("ABC-42");
  }

  @Test
  void retryRunsTheEffectOfItsStep() {
    StepEffect turn = mock(StepEffect.class);
    when(turn.step()).thenReturn(new ProgressStep.SessionTurn());
    ReconcileEffects effects = new ReconcileEffects(List.of(turn), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Retry(new ProgressStep.SessionTurn()));

    verify(turn).retry("ABC-42");
  }

  @Test
  void restartRunsTheEffectOfItsStep() {
    StepEffect turn = mock(StepEffect.class);
    when(turn.step()).thenReturn(new ProgressStep.SessionTurn());
    ReconcileEffects effects = new ReconcileEffects(List.of(turn), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Restart(new ProgressStep.SessionTurn()));

    verify(turn).restart("ABC-42");
  }

  @Test
  void stopOfStepWithEffectIsWrittenByTaskStops() {
    StepEffect turn = mock(StepEffect.class);
    when(turn.step()).thenReturn(new ProgressStep.SessionTurn());
    TaskStops stops = mock(TaskStops.class);
    ReconcileEffects effects = new ReconcileEffects(List.of(turn), stops);

    effects.apply(
        "ABC-42",
        new Decision.Stop(
            new ProgressStep.SessionTurn(),
            new TaskStop(TaskStop.Trigger.UNDELIVERED, 5L, "a step never landed")));

    verify(stops).stop("ABC-42", TaskStop.Trigger.UNDELIVERED, "a step never landed");
  }

  @Test
  void retryOfAnotherStepLeavesTheEffectAlone() {
    StepEffect deploy = mock(StepEffect.class);
    when(deploy.step()).thenReturn(new ProgressStep.Deploy());
    ReconcileEffects effects = new ReconcileEffects(List.of(deploy), mock(TaskStops.class));

    effects.apply("ABC-42", new Decision.Retry(new ProgressStep.SessionTurn()));

    verify(deploy, never()).retry("ABC-42");
  }
}
