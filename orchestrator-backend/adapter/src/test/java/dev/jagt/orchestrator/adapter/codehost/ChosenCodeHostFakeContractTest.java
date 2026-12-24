package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.testing.FakeCodeHost;

class ChosenCodeHostFakeContractTest extends ChosenCodeHostContractTest {

  private final CodeHost host = new FakeCodeHost().withOpenRequest(REMOTE, OPEN_BRANCH, OPEN_URL);

  @Override
  CodeHost host() {
    return host;
  }
}
