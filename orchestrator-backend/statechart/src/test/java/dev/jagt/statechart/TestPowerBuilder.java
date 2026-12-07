package dev.jagt.statechart;

import dev.jagt.statechart.FakeLamp.Event;
import dev.jagt.statechart.FakeLamp.Power;
import dev.jagt.statechart.FakeLamp.Press;
import dev.jagt.statechart.FakeLamp.Readings;
import java.util.Set;

record TestPowerBuilder() {

  static Statechart<Event, Readings, String> pressMovesPower() {
    return Statechart.<Event, Readings, String>builder()
        .states()
        .region(FakeLamp.POWER, Power.OFF, Set.of(Power.ON))
        .transitions()
        .on(FakeLamp.POWER, Power.OFF, Press.class)
        .to(Power.ON)
        .build();
  }
}
