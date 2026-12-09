package dev.jagt.orchestrator.acceptanceeval;

import org.springframework.beans.factory.annotation.Autowired;

class AcceptanceVerdictEvalShard3Test extends AcceptanceVerdictEvalTest {

  private final FakeAcceptanceRoundWorld round;

  @Autowired
  AcceptanceVerdictEvalShard3Test(FakeAcceptanceRoundWorld round) {
    super();
    this.round = round;
  }

  @Override
  public FakeAcceptanceRoundWorld get() {
    return round;
  }
}
