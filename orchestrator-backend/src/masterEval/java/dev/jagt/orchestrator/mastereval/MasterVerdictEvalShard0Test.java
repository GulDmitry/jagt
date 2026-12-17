package dev.jagt.orchestrator.mastereval;

import org.springframework.beans.factory.annotation.Autowired;

class MasterVerdictEvalShard0Test extends MasterVerdictEvalTest {

  private final MasterRoundWorldModel round;

  @Autowired
  MasterVerdictEvalShard0Test(MasterRoundWorldModel round) {
    super();
    this.round = round;
  }

  @Override
  public MasterRoundWorldModel get() {
    return round;
  }
}
