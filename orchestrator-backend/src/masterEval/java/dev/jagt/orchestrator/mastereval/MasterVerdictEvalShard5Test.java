package dev.jagt.orchestrator.mastereval;

import org.springframework.beans.factory.annotation.Autowired;

class MasterVerdictEvalShard5Test extends MasterVerdictEvalTest {

  private final FakeMasterRoundWorld round;

  @Autowired
  MasterVerdictEvalShard5Test(FakeMasterRoundWorld round) {
    super();
    this.round = round;
  }

  @Override
  public FakeMasterRoundWorld get() {
    return round;
  }
}
