package dev.jagt.orchestrator.adapter.host;

import dev.jagt.orchestrator.port.host.HostMachine;

class SystemHostLiveContractTest extends SystemHostContractTest {

  private final HostMachine host = new SystemHost();

  @Override
  HostMachine host() {
    return host;
  }
}
