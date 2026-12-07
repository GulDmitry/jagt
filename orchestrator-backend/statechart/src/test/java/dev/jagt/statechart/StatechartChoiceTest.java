package dev.jagt.statechart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.statechart.FakeLamp.Event;
import dev.jagt.statechart.FakeLamp.Mode;
import dev.jagt.statechart.FakeLamp.Power;
import dev.jagt.statechart.FakeLamp.Press;
import dev.jagt.statechart.FakeLamp.Readings;
import dev.jagt.statechart.FakeLamp.Stage;
import dev.jagt.statechart.FakeLamp.Tick;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class StatechartChoiceTest {

  private final Statechart<Event, Readings, String> brightGoesHigh =
      Statechart.<Event, Readings, String>builder()
          .states()
          .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH))
          .states()
          .datum(FakeLamp.LEVEL, Readings::level)
          .actions()
          .onExit(FakeLamp.STAGE, Stage.LOW, "exitLow")
          .actions()
          .onEntry(FakeLamp.STAGE, Stage.MID, "enterMid")
          .actions()
          .onEntry(FakeLamp.STAGE, Stage.HIGH, "enterHigh")
          .actions()
          .onEntry(FakeLamp.STAGE, Stage.LOW, "enterLow")
          .states()
          .choice(FakeLamp.STAGE, Stage.MID)
          .branch(active -> active.datum(FakeLamp.LEVEL) == Mode.BRIGHT, Stage.HIGH)
          .otherwise(Stage.LOW)
          .transitions()
          .on(FakeLamp.STAGE, Stage.LOW, Press.class)
          .emit("pressed")
          .to(Stage.MID)
          .build();

  @Nested
  class ChoiceRouting {
    @Test
    void choiceContinuesToTheFirstBranchWhoseGuardAllows() {
      Macrostep<String> step =
          brightGoesHigh.step(brightGoesHigh.initial(), new Readings(Mode.BRIGHT), new Press());

      assertThat(step.configuration().get(FakeLamp.STAGE)).isEqualTo(Stage.HIGH);
    }

    @Test
    void choiceTakesOtherwiseWhenNoBranchAllows() {
      Macrostep<String> step =
          brightGoesHigh.step(brightGoesHigh.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(FakeLamp.STAGE)).isEqualTo(Stage.LOW);
    }

    @Test
    void choiceBranchesAreTriedInDeclarationOrder() {
      Statechart<Event, Readings, String> chart =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .states()
              .choice(FakeLamp.STAGE, Stage.MID)
              .branch(_ -> true, Stage.HIGH)
              .branch(_ -> true, Stage.LOW)
              .otherwise(Stage.LOW)
              .transitions()
              .on(FakeLamp.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.configuration().get(FakeLamp.STAGE)).isEqualTo(Stage.HIGH);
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
              .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .actions()
              .onExit(FakeLamp.STAGE, Stage.LOW, "exitLow")
              .actions()
              .onEntry(FakeLamp.STAGE, Stage.LOW, "enterLow")
              .states()
              .choice(FakeLamp.STAGE, Stage.MID)
              .branch(active -> active.in(FakeLamp.STAGE, Stage.LOW), Stage.HIGH)
              .otherwise(Stage.LOW)
              .transitions()
              .on(FakeLamp.STAGE, Stage.LOW, Press.class)
              .emit("pressed")
              .to(Stage.MID)
              .build();

      Macrostep<String> step =
          leavingLowBack.step(leavingLowBack.initial(), new Readings(Mode.DIM), new Press());

      assertThat(step.effects()).containsExactly("exitLow", "pressed", "enterLow");
      assertThat(step.configuration().get(FakeLamp.STAGE)).isEqualTo(Stage.LOW);
    }
  }

  @Nested
  class ChoiceReporting {
    @Test
    void choiceWithoutOtherwiseIsReported() {
      StatechartBuilder<Event, Readings, String> builder =
          Statechart.<Event, Readings, String>builder()
              .states()
              .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .transitions()
              .on(FakeLamp.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID);
      builder.states().choice(FakeLamp.STAGE, Stage.MID).branch(_ -> true, Stage.HIGH);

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
              .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .transitions()
              .on(FakeLamp.STAGE, Stage.LOW, Press.class)
              .to(Stage.HIGH);
      builder.states().choice(FakeLamp.STAGE, Stage.MID);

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
              .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .compounds()
              .compound(FakeLamp.STAGE, Stage.LOW, Stage.HIGH, Stage.MID, Stage.HIGH)
              .states()
              .choice(FakeLamp.STAGE, Stage.MID)
              .otherwise(Stage.HIGH)
              .compounds()
              .history(FakeLamp.STAGE, Stage.LOW, History.SHALLOW, Stage.MID);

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
              .region(FakeLamp.STAGE, Stage.MID, Set.of(Stage.HIGH))
              .states()
              .choice(FakeLamp.STAGE, Stage.MID)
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
              .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .states()
              .choice(FakeLamp.STAGE, Stage.MID)
              .otherwise(Stage.HIGH)
              .transitions()
              .on(FakeLamp.STAGE, Stage.LOW, Press.class)
              .to(Stage.MID)
              .transitions()
              .on(FakeLamp.STAGE, Stage.MID, Tick.class)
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
              .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.MID, Stage.HIGH))
              .states()
              .choice(FakeLamp.STAGE, Stage.MID)
              .otherwise(Stage.HIGH)
              .transitions()
              .on(FakeLamp.STAGE, Stage.LOW, Press.class)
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
              .region(FakeLamp.STAGE, Stage.LOW, Set.of(Stage.HIGH))
              .states()
              .choice(FakeLamp.STAGE, Stage.MID)
              .otherwise(Stage.HIGH)
              .states()
              .choice(FakeLamp.STAGE, Stage.HIGH)
              .otherwise(Stage.MID)
              .transitions()
              .on(FakeLamp.STAGE, Stage.LOW, Press.class)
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
              .region(FakeLamp.POWER, Power.OFF)
              .actions()
              .doActivity(FakeLamp.POWER, Power.ON, "start", "stop")
              .transitions()
              .on(FakeLamp.POWER, Power.OFF, Press.class)
              .to(Power.ON)
              .transitions()
              .on(FakeLamp.POWER, Power.ON, Tick.class)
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
