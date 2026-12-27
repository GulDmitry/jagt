package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.stop.TaskStops;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReconcileEffectsSettleTest {

  @TempDir private Path root;

  @Test
  void tellsEveryEffectTheTaskSettled() {
    StepEffect first = mock(StepEffect.class);
    StepEffect second = mock(StepEffect.class);
    ReconcileEffects effects =
        reconcileEffects(stateService().withRoot(root).build())
            .build(List.of(first, second), mock(TaskStops.class));

    effects.settle("ABC-42");

    verify(first).settled("ABC-42");
    verify(second).settled("ABC-42");
  }
}
