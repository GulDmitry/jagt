package dev.jagt.orchestrator.service.reach;

import dev.jagt.orchestrator.port.reach.Reach;

class ReachLedgerLiveContractTest extends ReachLedgerContractTest {

  private final Reach reach = new ReachLedger();

  @Override
  Reach reach() {
    return reach;
  }
}
