package dev.jagt.statechart;

import dev.jagt.statechart.FakeLamp.Event;
import dev.jagt.statechart.FakeLamp.Press;
import dev.jagt.statechart.FakeLamp.Readings;
import dev.jagt.statechart.FakeLamp.Stage;
import java.util.Set;

record TestStageBuilder() {

  static Statechart<Event, Readings, String> compoundLow() {
    return Statechart.<Event, Readings, String>builder()
        .states()
        .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH))
        .compounds()
        .compound(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH, Stage.MID))
        .transitions()
        .on(FakeLamp.STAGE, Stage.MID, Press.class)
        .to(Stage.HIGH)
        .build();
  }
}
