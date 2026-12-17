package dev.jagt.statechart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.statechart.LampModel.Event;
import dev.jagt.statechart.LampModel.Hit;
import dev.jagt.statechart.LampModel.Mode;
import dev.jagt.statechart.LampModel.Power;
import dev.jagt.statechart.LampModel.Press;
import dev.jagt.statechart.LampModel.Readings;
import dev.jagt.statechart.LampModel.Stage;
import dev.jagt.statechart.LampModel.Tick;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MacrostepTest {

  private final StatechartBuilder<Event, Readings, String> powerOnly =
      Statechart.<Event, Readings, String>builder()
          .states()
          .region(LampModel.POWER, Power.OFF, Set.of(Power.ON));

  private final StatechartBuilder<Event, Readings, String> powerAndMode =
      Statechart.<Event, Readings, String>builder()
          .states()
          .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
          .states()
          .region(LampModel.MODE, Mode.DIM, Set.of(Mode.BRIGHT));

  private final Statechart<Event, Readings, String> litByPress =
      Statechart.<Event, Readings, String>builder()
          .states()
          .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
          .transitions()
          .on(LampModel.POWER, Power.OFF, Press.class)
          .emit("lit")
          .to(Power.ON)
          .build();

  private final Statechart<Event, Readings, String> pressMovesPower =
      TestPowerBuilder.pressMovesPower();

  @Nested
  class EventStepTransitions {
    @Test
    void regionMovesOnItsEventAndEmitsTheEffect() {

      Macrostep<String> step =
          litByPress.step(litByPress.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(LampModel.POWER)).isEqualTo(Power.ON);
      assertThat(step.effects()).containsExactly("lit");
    }

    @Test
    void transitionEmitsAnEffectBuiltFromTheEventThatTookIt() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .emitFor(event -> "took " + event)
              .to(Power.ON)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.effects()).containsExactly("took Press[]");
    }

    @Test
    void internalTransitionEmitsItsEffectAndNoExitEffect() {
      Statechart<Event, Readings, String> chart =
          powerOnly
              .actions()
              .onExit(LampModel.POWER, Power.OFF, "left off")
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .emit("pressed")
              .internal()
              .transitions()
              .on(LampModel.POWER, Power.OFF, Tick.class)
              .to(Power.ON)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(LampModel.POWER)).isEqualTo(Power.OFF);
      assertThat(step.effects()).containsExactly("pressed");
    }

    @Test
    void anExternalSelfTransitionStillExitsItsState() {
      Statechart<Event, Readings, String> chart =
          powerOnly
              .actions()
              .onExit(LampModel.POWER, Power.OFF, "left off")
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .emit("pressed")
              .to(Power.OFF)
              .transitions()
              .on(LampModel.POWER, Power.OFF, Tick.class)
              .to(Power.ON)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.effects()).containsExactly("left off", "pressed");
    }

    @Test
    void parallelRegionsTakeTheSameEventAgainstTheConfigurationFromBeforeTheStep() {
      Statechart<Event, Readings, String> chart =
          powerAndMode
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Press.class)
              .when((active, _) -> active.state(LampModel.POWER) == Power.OFF)
              .to(Mode.BRIGHT)
              .build();

      Configuration after =
          chart.step(chart.initial(), new Readings(Mode.DIM), new Press()).configuration();

      assertThat(after.toPlain()).containsEntry("power", "ON").containsEntry("mode", "BRIGHT");
    }

    @Test
    void anEventNoTransitionTakesChangesNothing() {
      Configuration start = litByPress.initial();

      Macrostep<String> step = litByPress.step(start, new Readings(Mode.DIM), new Hit());

      assertThat(step.configuration()).isEqualTo(start);
      assertThat(step.effects()).isEmpty();
    }
  }

  @Nested
  class GuardsAndDatum {
    @ParameterizedTest
    @CsvSource({"BRIGHT, ON", "DIM, OFF"})
    void guardOnAnotherRegionDecidesWhetherTheTransitionIsTaken(String mode, String power) {
      Statechart<Event, Readings, String> chart =
          powerAndMode
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .when((active, _) -> active.state(LampModel.MODE) == Mode.BRIGHT)
              .to(Power.ON)
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Tick.class)
              .to(Mode.BRIGHT)
              .build();
      Configuration start = chart.configuration(Map.of("power", "OFF", "mode", mode));

      Macrostep<String> step = chart.step(start, new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(LampModel.POWER)).isEqualTo(Power.valueOf(power));
    }

    @Test
    void datumIsReadFromTheDataModelWhateverTheEventAndNeverInTheConfiguration() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .datum(LampModel.LEVEL, Readings::level)
              .transitions()
              .on(LampModel.POWER, Power.OFF, Event.class)
              .when((active, _) -> active.datum(LampModel.LEVEL) == Mode.BRIGHT)
              .to(Power.ON)
              .build();

      Macrostep<String> bright = chart.step(chart.initial(), new Readings(Mode.BRIGHT), new Hit());
      Macrostep<String> dim = chart.step(chart.initial(), new Readings(Mode.DIM), new Hit());

      assertThat(chart.initial().toPlain()).containsOnlyKeys("power");
      assertThat(bright.configuration().get(LampModel.POWER)).isEqualTo(Power.ON);
      assertThat(dim.configuration().get(LampModel.POWER)).isEqualTo(Power.OFF);
    }

    @Test
    void guardReadsTheDatumItNamesAmongSeveral() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .datum(LampModel.LEVEL, Readings::level)
              .states()
              .datum(LampModel.GLOW, _ -> Mode.BRIGHT)
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .when((active, _) -> active.datum(LampModel.GLOW) == Mode.BRIGHT)
              .to(Power.ON)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(LampModel.POWER)).isEqualTo(Power.ON);
    }

    @Test
    void guardCannotReadRegionTheChartDoesNotHave() {
      Statechart<Event, Readings, String> chart =
          powerOnly
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .when((active, _) -> active.state(LampModel.MODE) == Mode.BRIGHT)
              .to(Power.ON)
              .build();
      Configuration start = chart.initial();

      assertThatThrownBy(() -> chart.step(start, new Readings(Mode.DIM), new Press()))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void datumNoGuardReadsIsNeverComputed() {
      AtomicInteger computed = new AtomicInteger();
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .datum(
                  LampModel.LEVEL,
                  facts -> {
                    computed.incrementAndGet();
                    return facts.level();
                  })
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .when((active, _) -> active.datum(LampModel.LEVEL) == Mode.BRIGHT)
              .to(Power.ON)
              .build();

      chart.step(chart.initial(), new Readings(Mode.BRIGHT), new Tick());

      assertThat(computed).hasValue(0);
    }

    @Test
    void datumTwoGuardsReadIsComputedOnceForTheMacrostep() {
      AtomicInteger computed = new AtomicInteger();
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.MODE, Mode.DIM, Set.of(Mode.BRIGHT))
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .datum(
                  LampModel.LEVEL,
                  facts -> {
                    computed.incrementAndGet();
                    return facts.level();
                  })
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Press.class)
              .when((active, _) -> active.datum(LampModel.LEVEL) == Mode.BRIGHT)
              .to(Mode.BRIGHT)
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .when((active, _) -> active.datum(LampModel.LEVEL) == Mode.BRIGHT)
              .to(Power.ON)
              .build();

      chart.step(chart.initial(), new Readings(Mode.BRIGHT), new Press());

      assertThat(computed).hasValue(1);
    }

    @Test
    void groupThatStaysIsTakenWhereItsGuardHoldsAndMovesNothing() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .datum(LampModel.LEVEL, Readings::level)
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .groups()
              .onMatching(
                  LampModel.POWER, Set.of(Power.OFF, Power.ON), "probe", Hit.class::isInstance)
              .when((active, _) -> active.datum(LampModel.LEVEL) == Mode.BRIGHT)
              .internal()
              .build();
      Configuration start = chart.initial();

      assertThat(chart.takes(LampModel.POWER, start, new Readings(Mode.BRIGHT), new Hit()))
          .isTrue();
      assertThat(chart.takes(LampModel.POWER, start, new Readings(Mode.DIM), new Hit())).isFalse();
      assertThat(chart.step(start, new Readings(Mode.BRIGHT), new Hit()).configuration())
          .isEqualTo(start);
      assertThat(chart.step(start, new Readings(Mode.BRIGHT), new Hit()).effects()).isEmpty();
    }

    @Test
    void takesCannotBeAskedOfRegionTheChartDoesNotStore() {
      Configuration start = pressMovesPower.initial();

      assertThatThrownBy(() ->
              pressMovesPower.takes(LampModel.MODE, start, new Readings(Mode.DIM), new Press()))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Nested
  class EffectOrdering {
    @Test
    void exitEffectsComeBeforeTransitionEffectsEachInDocumentOrder() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .region(LampModel.MODE, Mode.DIM, Set.of(Mode.BRIGHT))
              .actions()
              .onExit(LampModel.POWER, Power.OFF, "left off")
              .actions()
              .onExit(LampModel.MODE, Mode.DIM, "left dim")
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .emit("on")
              .to(Power.ON)
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Press.class)
              .emit("bright")
              .to(Mode.BRIGHT)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.effects()).containsExactly("left off", "left dim", "on", "bright");
    }

    @Test
    void entryRaiseRunsAfterTheEntryEffects() {
      Statechart<Event, Readings, String> chart =
          powerOnly
              .actions()
              .onEntry(LampModel.POWER, Power.ON, "entered")
              .actions()
              .raiseOnEntry(LampModel.POWER, Power.ON, new Tick())
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .transitions()
              .on(LampModel.POWER, Power.ON, Tick.class)
              .emit("ticked")
              .internal()
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.effects()).containsExactly("entered", "ticked");
    }
  }

  @Nested
  class RaisedAndCycles {
    @Test
    void raisedEventsRunToCompletionInTheOrderTheyWereRaised() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .emit("on")
              .raise(new Tick())
              .raise(new Hit())
              .to(Power.ON)
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Tick.class)
              .emit("tick")
              .to(Stage.MID)
              .transitions()
              .on(LampModel.STAGE, Stage.MID, Hit.class)
              .emit("hit")
              .to(Stage.HIGH)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(LampModel.STAGE)).isEqualTo(Stage.HIGH);
      assertThat(step.effects()).containsExactly("on", "tick", "hit");
    }

    @Test
    void cycleOfRaisedEventsStopsAtTheCeilingNamingTheCycle() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF)
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .raise(new Press())
              .to(Power.ON)
              .transitions()
              .on(LampModel.POWER, Power.ON, Press.class)
              .raise(new Press())
              .to(Power.OFF)
              .raiseCeiling(5)
              .build();
      Configuration start = chart.initial();

      assertThatThrownBy(() -> chart.step(start, new Readings(Mode.DIM), new Press()))
          .isInstanceOf(RaiseCeilingExceeded.class)
          .hasMessageContaining("power OFF->ON")
          .hasMessageContaining("power ON->OFF");
    }

    @Test
    void cycleRaisingExactlyTheCeilingIsAllowed() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .raise(new Tick())
              .to(Stage.MID)
              .transitions()
              .on(LampModel.STAGE, Stage.MID, Tick.class)
              .to(Stage.HIGH)
              .raiseCeiling(1)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(LampModel.STAGE)).isEqualTo(Stage.HIGH);
    }

    @Test
    void alwaysCycleStopsAtTheCeilingNamingTheCycle() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF)
              .transitions()
              .always(LampModel.POWER, Power.OFF)
              .to(Power.ON)
              .transitions()
              .always(LampModel.POWER, Power.ON)
              .to(Power.OFF)
              .raiseCeiling(5)
              .build();
      Configuration start = chart.initial();

      assertThatThrownBy(() -> chart.step(start, new Readings(Mode.DIM), new Tick()))
          .isInstanceOf(RaiseCeilingExceeded.class)
          .hasMessageContaining("power OFF->ON")
          .hasMessageContaining("power ON->OFF");
    }
  }

  @Nested
  class AlwaysTransitions {
    @Test
    void firedListsEveryTransitionTheMacrostepTookInOrderEventlessFollowUpIncluded() {
      Statechart<Event, Readings, String> chart =
          powerAndMode
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .transitions()
              .always(LampModel.MODE, Mode.DIM)
              .whenActive(active -> active.state(LampModel.POWER) == Power.ON)
              .to(Mode.BRIGHT)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.fired())
          .containsExactly(
              new Fired("power", "OFF", "ON", "Press", false),
              new Fired("mode", "DIM", "BRIGHT", "always", true));
    }

    @Test
    void alwaysTransitionIsTakenOnceTheEventIsSpent() {
      Statechart<Event, Readings, String> chart =
          powerOnly
              .transitions()
              .always(LampModel.POWER, Power.OFF)
              .emit("auto")
              .to(Power.ON)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Tick());

      assertThat(step.configuration().get(LampModel.POWER)).isEqualTo(Power.ON);
      assertThat(step.effects()).containsExactly("auto");
    }

    @Test
    void alwaysTransitionWaitsWhileItsGuardRefuses() {
      Statechart<Event, Readings, String> chart =
          powerAndMode
              .transitions()
              .always(LampModel.POWER, Power.OFF)
              .whenActive(active -> active.state(LampModel.MODE) == Mode.BRIGHT)
              .to(Power.ON)
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Press.class)
              .to(Mode.BRIGHT)
              .build();

      Macrostep<String> idle = chart.step(chart.initial(), new Readings(Mode.DIM), new Tick());
      Macrostep<String> pressed = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(idle.configuration().get(LampModel.POWER)).isEqualTo(Power.OFF);
      assertThat(pressed.configuration().get(LampModel.POWER)).isEqualTo(Power.ON);
    }

    @Test
    void alwaysTransitionRefusesGuardThatReadsEvent() {
      TransitionBuilder<Event, Readings, String, Power> always =
          powerOnly.transitions().always(LampModel.POWER, Power.OFF);

      assertThatThrownBy(() -> always.when((_, _) -> true))
          .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void alwaysTransitionRefusesEffectThatReadsEvent() {
      TransitionBuilder<Event, Readings, String, Power> always =
          powerOnly.transitions().always(LampModel.POWER, Power.OFF);

      assertThatThrownBy(() -> always.emitFor(_ -> "x")).isInstanceOf(IllegalStateException.class);
    }
  }

  @Nested
  class ChartCompletion {
    @Test
    void everyRegionFinalRaisesTheChartsCompletionAndHalts() {
      Statechart<Event, Readings, String> chart =
          powerAndMode
              .completion(done -> done instanceof Completed.WholeChart ? new Tick() : new Hit())
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Press.class)
              .to(Mode.BRIGHT)
              .transitions()
              .on(LampModel.POWER, Power.ON, Tick.class)
              .emit("chart done")
              .internal()
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.effects()).containsExactly("chart done");
      assertThat(step.halted()).isTrue();
    }

    @Test
    void chartKeepsRunningWhileRegionIsOpen() {
      Statechart<Event, Readings, String> chart =
          powerAndMode
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Hit.class)
              .to(Mode.BRIGHT)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(LampModel.POWER)).isEqualTo(Power.ON);
      assertThat(step.halted()).isFalse();
    }

    @Test
    void configurationKeepsItsRegionsInDeclarationOrderWhicheverRegionMoved() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID)
              .transitions()
              .on(LampModel.STAGE, Stage.MID, Press.class)
              .to(Stage.HIGH)
              .transitions()
              .on(LampModel.POWER, Power.OFF, Tick.class)
              .to(Power.ON)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().toPlain().keySet()).containsExactly("stage", "power");
    }
  }
}
