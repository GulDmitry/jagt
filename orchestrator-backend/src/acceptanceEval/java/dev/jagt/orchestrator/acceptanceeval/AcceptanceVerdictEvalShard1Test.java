package dev.jagt.orchestrator.acceptanceeval;

import org.springframework.beans.factory.annotation.Autowired;

class AcceptanceVerdictEvalShard1Test extends AcceptanceVerdictEvalTest {

  private final FakeAcceptanceRoundWorld round;

  @Autowired
  AcceptanceVerdictEvalShard1Test(FakeAcceptanceRoundWorld round) {
    super();
    this.round = round;
  }

  @Override
  public FakeAcceptanceRoundWorld get() {
    return round;
  }
}
