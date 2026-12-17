package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StepClocksTest {

  @Test
  void hostReadWaitsThreeOfTheLongestPollCadences() {
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(ConfigFile.defaults());

    Budgets budgets =
        new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()).budgets();

    assertThat(budgets.hostRead()).isEqualTo(Duration.ofHours(3));
    assertThat(budgets.reachLost()).isFalse();
  }

  @Test
  void verificationWaitsTheLongestProjectsVerifyTimeoutAndOneWatchdogWait() {
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop", projectConfig().withVerifyMinutes(10).build(),
                        "front", projectConfig().withVerifyMinutes(30).build())));

    Budgets budgets =
        new StepClocks(OrchestratorProperties.defaults(), config, new ReachLedger()).budgets();

    assertThat(budgets.verification()).isEqualTo(Duration.ofMinutes(35));
  }

  @Test
  void lostReachOfJagtsOwnIsHeldOnTheBudgets() {
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    ReachLedger reach = new ReachLedger();
    reach.lost(new ReachLost("cli", "host.invalid", List.of(), "not logged in"));

    Budgets budgets = new StepClocks(OrchestratorProperties.defaults(), config, reach).budgets();

    assertThat(budgets.reachLost()).isTrue();
  }
}
