package dev.jagt.statechart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.statechart.LampModel.Event;
import dev.jagt.statechart.LampModel.Gear;
import dev.jagt.statechart.LampModel.Hit;
import dev.jagt.statechart.LampModel.Mode;
import dev.jagt.statechart.LampModel.Power;
import dev.jagt.statechart.LampModel.Press;
import dev.jagt.statechart.LampModel.Readings;
import dev.jagt.statechart.LampModel.Stage;
import dev.jagt.statechart.LampModel.Tick;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class StatechartTest {

  private final StatechartBuilder<Event, Readings, String> stageFromLow =
      Statechart.<Event, Readings, String>builder()
          .states()
          .region(LampModel.STAGE, Stage.LOW)
          .transitions()
          .on(LampModel.STAGE, Stage.LOW, Press.class)
          .to(Stage.MID);

  private final Statechart<Event, Readings, String> pressMovesPower =
      TestPowerBuilder.pressMovesPower();

  @Nested
  class ProblemValidation {
    @Test
    void stateNothingReachesIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.MID, Stage.HIGH))
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .containsExactly("state stage.HIGH is unreachable"));
    }

    @Test
    void nonFinalStateWithNoTransitionOutIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF)
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems()).containsExactly("state power.ON has no way out"));
    }

    @Test
    void regionDeclaredTwiceIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .contains("region power is declared more than once"));
    }

    @Test
    void transitionOnDatumIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .datum(LampModel.LEVEL, Readings::level)
              .transitions()
              .on(LampModel.LEVEL_REGION, Mode.DIM, Press.class)
              .to(Mode.BRIGHT);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems()).containsExactly("datum level has a transition"));
    }

    @Test
    void datumDeclaredTwiceIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .datum(LampModel.LEVEL, Readings::level)
              .states()
              .datum(LampModel.LEVEL, Readings::level)
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .containsExactly("region level is declared more than once"));
    }

    @Test
    void regionIsJudgedByItsOwnTransitionsAlone() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.MODE, Mode.DIM, Set.of(Mode.BRIGHT))
              .states()
              .region(LampModel.GLOW_REGION, Mode.DIM, Set.of(Mode.BRIGHT))
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Tick.class)
              .to(Mode.BRIGHT);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .containsExactly(
                          "state glow.DIM has no way out", "state glow.BRIGHT is unreachable"));
    }

    @Test
    void stateOnlyAnUnreachableStateLeadsToIsUnreachable() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.LOW, Stage.HIGH))
              .transitions()
              .on(LampModel.STAGE, Stage.MID, Press.class)
              .to(Stage.HIGH);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .containsExactly(
                          "state stage.MID is unreachable", "state stage.HIGH is unreachable"));
    }

    @Test
    void everyProblemIsReportedAtOnce() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of())
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .containsExactly(
                          "state stage.MID has no way out",
                          "state stage.HIGH has no way out",
                          "state stage.HIGH is unreachable"));
    }
  }

  @Nested
  class ConfigurationPlainData {
    @Test
    void configurationRoundTripsThroughItsPlainData() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .region(LampModel.MODE, Mode.DIM, Set.of(Mode.BRIGHT))
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Tick.class)
              .to(Mode.BRIGHT)
              .build();
      Configuration moved =
          chart.step(chart.initial(), new Readings(Mode.DIM), new Tick()).configuration();

      Configuration restored = chart.configuration(moved.toPlain());

      assertThat(moved.toPlain()).containsEntry("power", "OFF").containsEntry("mode", "BRIGHT");
      assertThat(restored).isEqualTo(moved).hasSameHashCodeAs(moved).isNotEqualTo(chart.initial());
    }

    @Test
    void configurationNamingAnUnknownStateIsRejected() {
      Map<String, String> plain = Map.of("power", "BROKEN");

      assertThatThrownBy(() -> pressMovesPower.configuration(plain))
          .isInstanceOfSatisfying(
              InvalidConfiguration.class,
              invalid ->
                  assertThat(invalid.problems())
                      .containsExactly("region power has no known state, got BROKEN"));
    }

    @Test
    void configurationNamingAnUnknownRegionIsRejected() {
      Map<String, String> plain = Map.of("power", "OFF", "mode", "DIM");

      assertThatThrownBy(() -> pressMovesPower.configuration(plain))
          .isInstanceOfSatisfying(
              InvalidConfiguration.class,
              invalid -> assertThat(invalid.problems()).containsExactly("no region mode"));
    }

    @Test
    void configurationCannotBeAskedForRegionTheChartDoesNotStore() {
      Configuration start = pressMovesPower.initial();

      assertThatThrownBy(() -> start.get(LampModel.MODE))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Nested
  class MermaidRendering {
    @Test
    void theRenderingIsStableMermaidDiagramOfEveryRegion() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF, Set.of(Power.ON))
              .states()
              .region(LampModel.MODE, Mode.DIM, Set.of(Mode.BRIGHT))
              .states()
              .datum(LampModel.LEVEL, Readings::level)
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .transitions()
              .on(LampModel.POWER, Power.ON, Press.class)
              .to(Power.OFF)
              .transitions()
              .on(LampModel.MODE, Mode.DIM, Tick.class)
              .to(Mode.BRIGHT)
              .build();

      assertThat(chart.render())
          .isEqualTo(
              """
              stateDiagram-v2
                  state power {
                      state "OFF" as power_OFF
                      state "ON" as power_ON
                      [*] --> power_OFF
                      power_OFF --> power_ON : Press
                      power_ON --> power_OFF : Press
                      power_ON --> [*]
                  }
                  --
                  state mode {
                      state "DIM" as mode_DIM
                      state "BRIGHT" as mode_BRIGHT
                      [*] --> mode_DIM
                      mode_DIM --> mode_BRIGHT : Tick
                      mode_BRIGHT --> [*]
                  }
                  %% data level
              """);
    }

    @Test
    void transitionDeclaredFromSetIsDrawnAsOneLabelledTransitionFromTheSet() {
      Statechart<Event, Readings, String> chart =
          stageFromLow
              .groups()
              .onMatching(
                  LampModel.STAGE, Set.of(Stage.LOW, Stage.MID), "tick", Tick.class::isInstance)
              .to(Stage.HIGH)
              .groups()
              .onMatching(LampModel.STAGE, Set.of(Stage.HIGH), "hit", Hit.class::isInstance)
              .to(Stage.LOW)
              .build();

      assertThat(chart.render())
          .isEqualTo(
              """
              stateDiagram-v2
                  state stage {
                      state "LOW" as stage_LOW
                      state "MID" as stage_MID
                      state "HIGH" as stage_HIGH
                      [*] --> stage_LOW
                      stage_LOW --> stage_MID : Press
                      state "all but HIGH" as stage_from_1
                      stage_from_1 --> stage_HIGH : tick
                      stage_HIGH --> stage_LOW : hit
                  }
              """);
    }

    @Test
    void transitionDeclaredFromFewOfManyStatesNamesThoseStates() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.GEAR, Gear.P, Set.of(Gear.D))
              .transitions()
              .on(LampModel.GEAR, Gear.P, Press.class)
              .to(Gear.R)
              .groups()
              .onMatching(LampModel.GEAR, Set.of(Gear.P, Gear.R), "tick", Tick.class::isInstance)
              .to(Gear.N)
              .transitions()
              .on(LampModel.GEAR, Gear.N, Hit.class)
              .to(Gear.D)
              .build();

      assertThat(chart.render())
          .isEqualTo(
              """
              stateDiagram-v2
                  state gear {
                      state "P" as gear_P
                      state "R" as gear_R
                      state "N" as gear_N
                      state "D" as gear_D
                      [*] --> gear_P
                      gear_P --> gear_R : Press
                      state "P, R" as gear_from_1
                      gear_from_1 --> gear_N : tick
                      gear_N --> gear_D : Hit
                      gear_D --> [*]
                  }
              """);
    }

    @Test
    void transitionDeclaredFromEveryStateIsDrawnOnce() {
      Statechart<Event, Readings, String> chart =
          stageFromLow
              .groups()
              .onMatching(
                  LampModel.STAGE,
                  Set.of(Stage.LOW, Stage.MID, Stage.HIGH),
                  "tick",
                  Tick.class::isInstance)
              .to(Stage.HIGH)
              .build();

      assertThat(chart.render())
          .isEqualTo(
              """
              stateDiagram-v2
                  state stage {
                      state "LOW" as stage_LOW
                      state "MID" as stage_MID
                      state "HIGH" as stage_HIGH
                      [*] --> stage_LOW
                      stage_LOW --> stage_MID : Press
                      state "all" as stage_from_1
                      stage_from_1 --> stage_HIGH : tick
                  }
              """);
    }

    @Test
    void transitionDeclaredFromSetStaysInTheSourceThatIsItsTarget() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .groups()
              .onMatching(
                  LampModel.STAGE, Set.of(Stage.LOW, Stage.MID), "tick", Tick.class::isInstance)
              .emit("moved")
              .to(Stage.MID)
              .transitions()
              .on(LampModel.STAGE, Stage.MID, Press.class)
              .to(Stage.HIGH)
              .build();

      Macrostep<String> step =
          chart.step(
              chart.configuration(Map.of("stage", "MID")), new Readings(Mode.DIM), new Tick());

      assertThat(step.effects()).containsExactly("moved");
    }
  }
}
