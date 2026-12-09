package dev.jagt.orchestrator.mastereval;

import org.springframework.beans.factory.annotation.Autowired;

class MasterVerdictEvalShard4Test extends MasterVerdictEvalTest {

  private final FakeMasterRoundWorld round;

  @Autowired
  MasterVerdictEvalShard4Test(FakeMasterRoundWorld round) {
    super();
    this.round = round;
  }

  @Override
  public FakeMasterRoundWorld get() {
    return round;
  }
}
