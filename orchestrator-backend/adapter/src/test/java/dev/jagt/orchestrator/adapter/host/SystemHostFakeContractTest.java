package dev.jagt.orchestrator.adapter.host;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.testing.FakeHost;

class SystemHostFakeContractTest extends SystemHostContractTest {

  private final HostMachine host = FakeHost.machine();

  @Override
  HostMachine host() {
    return host;
  }
}
