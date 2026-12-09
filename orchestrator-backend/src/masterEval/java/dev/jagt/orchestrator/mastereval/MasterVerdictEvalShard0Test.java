package dev.jagt.orchestrator.mastereval;

import org.springframework.beans.factory.annotation.Autowired;

class MasterVerdictEvalShard0Test extends MasterVerdictEvalTest {

  private final FakeMasterRoundWorld round;

  @Autowired
  MasterVerdictEvalShard0Test(FakeMasterRoundWorld round) {
    super();
    this.round = round;
  }

  @Override
  public FakeMasterRoundWorld get() {
    return round;
  }
}
