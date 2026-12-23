package dev.jagt.orchestrator.job.fault;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import net.jqwik.api.Property;

class FaultHumanPressProperties {

  @Property(tries = 1)
  void aHumanPressingDeployAgainOnTheSameArrivalIsNoJobTellingTwice() {
    List<FaultEventModel> steps =
        List.of(
            FaultEventModel.PRESS_DEPLOY,
            FaultEventModel.PRESS_DEPLOY,
            FaultEventModel.PRESS_DEPLOY);
    try (FakeFaultWorld world = new FakeFaultWorld(0)) {
      world.runChecked(steps);

      assertThat(world.breaches()).as(world.told(steps.toString())).isEmpty();
    }
  }
}
