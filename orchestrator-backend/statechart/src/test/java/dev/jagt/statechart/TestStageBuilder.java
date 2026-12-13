package dev.jagt.statechart;

import dev.jagt.statechart.LampModel.Event;
import dev.jagt.statechart.LampModel.Press;
import dev.jagt.statechart.LampModel.Readings;
import dev.jagt.statechart.LampModel.Stage;
import java.util.Set;

record TestStageBuilder() {

  static Statechart<Event, Readings, String> compoundLow() {
    return Statechart.<Event, Readings, String>builder()
        .states()
        .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
        .compounds()
        .compound(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH, Stage.MID))
        .transitions()
        .on(LampModel.STAGE, Stage.MID, Press.class)
        .to(Stage.HIGH)
        .build();
  }
}
