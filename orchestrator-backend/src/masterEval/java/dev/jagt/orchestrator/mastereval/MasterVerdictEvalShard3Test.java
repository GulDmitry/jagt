package dev.jagt.orchestrator.mastereval;

import org.springframework.beans.factory.annotation.Autowired;

class MasterVerdictEvalShard3Test extends MasterVerdictEvalTest {

  private final MasterRoundWorldModel round;

  @Autowired
  MasterVerdictEvalShard3Test(MasterRoundWorldModel round) {
    super();
    this.round = round;
  }

  @Override
  public MasterRoundWorldModel get() {
    return round;
  }
}
