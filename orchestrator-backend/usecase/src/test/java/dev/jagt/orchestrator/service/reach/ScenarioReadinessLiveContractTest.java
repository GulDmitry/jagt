package dev.jagt.orchestrator.service.reach;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.RoleOptions;
import dev.jagt.orchestrator.port.reach.ScenarioReach;
import dev.jagt.orchestrator.service.role.RoleSettings;

class ScenarioReadinessLiveContractTest extends ScenarioReadinessContractTest {

  private final RoleSettings settings = mock(RoleSettings.class);

  @Override
  ScenarioReach roleOnWithWorkspace() {
    when(settings.load()).thenReturn(RoleOptions.defaults().withEnabled(true).withWorkspace("/ws"));
    return new ScenarioReadiness(settings);
  }

  @Override
  ScenarioReach roleOff() {
    when(settings.load())
        .thenReturn(RoleOptions.defaults().withEnabled(false).withWorkspace("/ws"));
    return new ScenarioReadiness(settings);
  }

  @Override
  ScenarioReach roleOnWithoutWorkspace() {
    when(settings.load()).thenReturn(RoleOptions.defaults().withEnabled(true).withWorkspace(""));
    return new ScenarioReadiness(settings);
  }
}
