package dev.jagt.statechart;

import dev.jagt.statechart.LampModel.Event;
import dev.jagt.statechart.LampModel.Power;
import dev.jagt.statechart.LampModel.Press;
import dev.jagt.statechart.LampModel.Readings;
import java.util.Set;

record TestPowerBuilder() {

  static Statechart<Event, Readings, String> pressMovesPower() {
    return Statechart.<Event, Readings, String>builder()
        .states()
        .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
        .transitions()
        .on(LampModel.POWER, Power.OFF, Press.class)
        .to(Power.ON)
        .build();
  }
}
