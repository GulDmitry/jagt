package dev.jagt.orchestrator.adapter.macos;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.KeepAwake;

class CaffeinateLiveContractTest extends CaffeinateContractTest {

  private final FakeProcesses processes = new FakeProcesses();
  private final KeepAwake keepAwake = new Caffeinate(processes);

  @Override
  KeepAwake keepAwake() {
    return keepAwake;
  }

  @Override
  boolean awake() {
    return processes.heldAlive();
  }
}
