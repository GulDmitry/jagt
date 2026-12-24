package dev.jagt.orchestrator.service.reach;

import dev.jagt.orchestrator.port.reach.ScenarioReach;
import dev.jagt.orchestrator.testing.FakeScenarioReach;

class ScenarioReadinessFakeContractTest extends ScenarioReadinessContractTest {

  @Override
  ScenarioReach roleOnWithWorkspace() {
    return FakeScenarioReach.open();
  }

  @Override
  ScenarioReach roleOff() {
    return FakeScenarioReach.closed();
  }

  @Override
  ScenarioReach roleOnWithoutWorkspace() {
    return FakeScenarioReach.closed();
  }
}
