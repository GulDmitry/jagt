package dev.jagt.orchestrator.acceptanceeval;

import org.springframework.beans.factory.annotation.Autowired;

class AcceptanceVerdictEvalShard0Test extends AcceptanceVerdictEvalTest {

  private final AcceptanceRoundWorldModel round;

  @Autowired
  AcceptanceVerdictEvalShard0Test(AcceptanceRoundWorldModel round) {
    super();
    this.round = round;
  }

  @Override
  public AcceptanceRoundWorldModel get() {
    return round;
  }
}
