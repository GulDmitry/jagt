package dev.jagt.orchestrator.adapter.macos;

import dev.jagt.orchestrator.port.host.KeepAwake;
import dev.jagt.orchestrator.testing.FakeKeepAwake;

class CaffeinateFakeContractTest extends CaffeinateContractTest {

  private final FakeKeepAwake keepAwake = new FakeKeepAwake();

  @Override
  KeepAwake keepAwake() {
    return keepAwake;
  }

  @Override
  boolean awake() {
    return keepAwake.held();
  }
}
