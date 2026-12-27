package dev.jagt.orchestrator.job.reconcile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.job.StepClocks;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import org.junit.jupiter.api.Test;

class ReconcileJobNameTest {

  private final ReconcileJob job =
      new ReconcileJob(
          mock(Reconciliations.class),
          mock(StepClocks.class),
          mock(ConfigService.class),
          mock(NewToShip.class),
          mock(ReconcileEffects.class));

  @Test
  void theJobIsKnownByItsConfigKey() {
    assertThat(job.id()).isEqualTo("reconcile");
  }

  @Test
  void theJobIsDescribedOnTheBoard() {
    assertThat(job.describe()).isNotBlank();
  }
}
