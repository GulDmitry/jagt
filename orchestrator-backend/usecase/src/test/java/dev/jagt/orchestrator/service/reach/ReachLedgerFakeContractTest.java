package dev.jagt.orchestrator.service.reach;

import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.testing.FakeReach;

class ReachLedgerFakeContractTest extends ReachLedgerContractTest {

  private final Reach reach = new FakeReach();

  @Override
  Reach reach() {
    return reach;
  }
}
