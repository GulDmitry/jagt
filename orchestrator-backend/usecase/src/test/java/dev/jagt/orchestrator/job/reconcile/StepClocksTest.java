package dev.jagt.orchestrator.job.reconcile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Reconciler;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class StepClocksTest {

  @Test
  void hostReadWaitsThreeOfTheLongestPollCadences() {
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(ConfigFile.defaults());

    Reconciler.Budgets budgets =
        new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()).budgets();

    assertThat(budgets.hostRead()).isEqualTo(Duration.ofHours(3));
    assertThat(budgets.reachLost()).isFalse();
  }

  @Test
  void lostReachOfJagtsOwnIsHeldOnTheBudgets() {
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    ReachLedger reach = new ReachLedger();
    reach.lost(new ReachLost("cli", "host.invalid", List.of(), "not logged in"));

    Reconciler.Budgets budgets =
        new StepClocks(OrchestratorProperties.defaults(), config, reach).budgets();

    assertThat(budgets.reachLost()).isTrue();
  }
}
