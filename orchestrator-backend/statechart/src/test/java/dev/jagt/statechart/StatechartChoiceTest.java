package dev.jagt.statechart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.statechart.LampModel.Event;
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

class StatechartChoiceTest {

  private final Statechart<Event, Readings, String> brightGoesHigh =
      Statechart.<Event, Readings, String>builder()
          .states()
          .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
          .states()
          .datum(LampModel.LEVEL, Readings::level)
          .actions()
          .onExit(LampModel.STAGE, Stage.LOW, "exitLow")
          .actions()
          .onEntry(LampModel.STAGE, Stage.MID, "enterMid")
          .actions()
          .onEntry(LampModel.STAGE, Stage.HIGH, "enterHigh")
          .actions()
          .onEntry(LampModel.STAGE, Stage.LOW, "enterLow")
          .states()
          .choice(LampModel.STAGE, Stage.MID)
          .branch(active -> active.datum(LampModel.LEVEL) == Mode.BRIGHT, Stage.HIGH)
          .otherwise(Stage.LOW)
          .transitions()
          .on(LampModel.STAGE, Stage.LOW, Press.class)
          .emit("pressed")
          .to(Stage.MID)
          .build();

  @Nested
  class ChoiceRouting {
    @Test
    void choiceContinuesToTheFirstBranchWhoseGuardAllows() {
      Macrostep<String> step =
          brightGoesHigh.step(brightGoesHigh.initial(), new Readings(Mode.BRIGHT), new Press());

      assertThat(step.configuration().get(LampModel.STAGE)).isEqualTo(Stage.HIGH);
    }

    @Test
    void choiceTakesOtherwiseWhenNoBranchAllows() {
      Macrostep<String> step =
          brightGoesHigh.step(brightGoesHigh.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(LampModel.STAGE)).isEqualTo(Stage.LOW);
    }

    @Test
    void choiceBranchesAreTriedInDeclarationOrder() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .states()
              .choice(LampModel.STAGE, Stage.MID)
              .branch(_ -> true, Stage.HIGH)
              .branch(_ -> true, Stage.LOW)
              .otherwise(Stage.LOW)
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(LampModel.STAGE)).isEqualTo(Stage.HIGH);
    }

    @Test
    void choiceIsPassedThroughSoOnlyTheBranchIsEntered() {
      Macrostep<String> step =
          brightGoesHigh.step(brightGoesHigh.initial(), new Readings(Mode.BRIGHT), new Press());

      assertThat(step.effects()).containsExactly("exitLow", "pressed", "enterHigh");
    }

    @Test
    void choiceIsNeverPartOfStableConfiguration() {
      Map<String, String> plain = Map.of("stage", "MID");

      assertThatThrownBy(() -> brightGoesHigh.configuration(plain))
          .isInstanceOf(InvalidConfiguration.class);
    }

    @Test
    void choiceGuardReadsTheConfigurationAfterTheTransitionLeftItsSource() {
      Statechart<Event, Readings, String> leavingLowBack =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .actions()
              .onExit(LampModel.STAGE, Stage.LOW, "exitLow")
              .actions()
              .onEntry(LampModel.STAGE, Stage.LOW, "enterLow")
              .states()
              .choice(LampModel.STAGE, Stage.MID)
              .branch(active -> active.in(LampModel.STAGE, Stage.LOW), Stage.HIGH)
              .otherwise(Stage.LOW)
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .emit("pressed")
              .to(Stage.MID)
              .build();

      Macrostep<String> step =
          leavingLowBack.step(leavingLowBack.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.effects()).containsExactly("exitLow", "pressed", "enterLow");
      assertThat(step.configuration().get(LampModel.STAGE)).isEqualTo(Stage.LOW);
    }
  }

  @Nested
  class ChoiceReporting {
    @Test
    void choiceWithoutOtherwiseIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID);
      builder.states().choice(LampModel.STAGE, Stage.MID).branch(_ -> true, Stage.HIGH);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .containsExactly("choice stage.MID has no otherwise"));
    }

    @Test
    void choiceDeclaredWithoutBranchesIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .to(Stage.HIGH);
      builder.states().choice(LampModel.STAGE, Stage.MID);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems()).contains("choice stage.MID has no otherwise"));
    }

    @Test
    void choiceAsHistoryDefaultIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .compounds()
              .compound(LampModel.STAGE, Stage.LOW, Stage.HIGH, Stage.MID, Stage.HIGH)
              .states()
              .choice(LampModel.STAGE, Stage.MID)
              .otherwise(Stage.HIGH)
              .compounds()
              .history(LampModel.STAGE, Stage.LOW, History.SHALLOW, Stage.MID);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .contains("choice stage.MID is the default of a history"));
    }

    @Test
    void choiceAsRegionInitialStateIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.MID, Set.of(Stage.HIGH))
              .states()
              .choice(LampModel.STAGE, Stage.MID)
              .otherwise(Stage.HIGH);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid -> assertThat(invalid.problems()).contains("choice stage.MID is initial"));
    }

    @Test
    void choiceWithTransitionOutIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .states()
              .choice(LampModel.STAGE, Stage.MID)
              .otherwise(Stage.HIGH)
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID)
              .transitions()
              .on(LampModel.STAGE, Stage.MID, Tick.class)
              .to(Stage.HIGH);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems()).contains("choice stage.MID has a transition"));
    }

    @Test
    void finalChoiceIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.MID, Stage.HIGH))
              .states()
              .choice(LampModel.STAGE, Stage.MID)
              .otherwise(Stage.HIGH)
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid -> assertThat(invalid.problems()).contains("choice stage.MID is final"));
    }

    @Test
    void choicesLeadingBackToEachOtherAreReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .states()
              .choice(LampModel.STAGE, Stage.MID)
              .otherwise(Stage.HIGH)
              .states()
              .choice(LampModel.STAGE, Stage.HIGH)
              .otherwise(Stage.MID)
              .transitions()
              .on(LampModel.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .contains(
                          "choice stage.MID leads back to itself",
                          "choice stage.HIGH leads back to itself"));
    }
  }

  @Nested
  class ChoiceRendering {
    @Test
    void choiceIsDrawnWithItsBranches() {
      String drawn = brightGoesHigh.render();

      assertThat(drawn)
          .contains(
              "state stage_MID <<choice>>",
              "stage_MID --> stage_HIGH : [branch]",
              "stage_MID --> stage_LOW : [otherwise]");
    }

    @Test
    void doActivityStartsOnEntryAndStopsOnExit() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(LampModel.POWER, Power.OFF)
              .actions()
              .doActivity(LampModel.POWER, Power.ON, "start", "stop")
              .transitions()
              .on(LampModel.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .transitions()
              .on(LampModel.POWER, Power.ON, Tick.class)
              .to(Power.OFF)
              .build();

      Macrostep<String> started = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());
      Macrostep<String> stopped =
          chart.step(started.configuration(), new Readings(Mode.DIM), new Tick());

      assertThat(started.effects()).containsExactly("start");
      assertThat(stopped.effects()).containsExactly("stop");
    }
  }
}
