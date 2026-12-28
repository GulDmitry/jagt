package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.testing.FakeIntakeCadence;

class IntakeCadenceFakeContractTest extends IntakeCadenceContractTest {

  @Override
  IntakeCadence cadence() {
    return new FakeIntakeCadence(10);
  }
}
