package dev.jagt.statechart;

import static dev.jagt.statechart.TestParallelBuilder.LEFT;
import static dev.jagt.statechart.TestParallelBuilder.OUTER;
import static dev.jagt.statechart.TestParallelBuilder.RIGHT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.statechart.TestIrpBuilder.Ev;
import dev.jagt.statechart.TestParallelBuilder.Branch;
import dev.jagt.statechart.TestParallelBuilder.Outer;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class StatechartParallelTest {

  private static final Map<String, String> INSIDE =
      Map.of("outer", "P", "left", "WORKING", "right", "WORKING");

  @Nested
  class ParallelEntryExit {
    @Test
    void parallelStateIsEnteredWithItsRegionsInDocumentOrder() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .actions()
              .onEntry(OUTER, Outer.P, "enter P")
              .actions()
              .onEntry(LEFT, Branch.WORKING, "enter left")
              .actions()
              .onEntry(RIGHT, Branch.WORKING, "enter right")
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("enter P", "enter left", "enter right");
      assertThat(step.configuration().toPlain()).isEqualTo(INSIDE);
    }

    @Test
    void parallelStateIsExitedWithItsRegionsLastRegionFirst() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .actions()
              .onExit(OUTER, Outer.P, "exit P")
              .actions()
              .onExit(LEFT, Branch.WORKING, "exit left")
              .actions()
              .onExit(RIGHT, Branch.WORKING, "exit right")
              .build();

      Macrostep<String> step = chart.step(chart.configuration(INSIDE), "", new Ev("leave"));

      assertThat(step.effects()).containsExactly("exit right", "exit left", "exit P");
      assertThat(step.configuration().toPlain()).isEqualTo(Map.of("outer", "DONE"));
      assertThat(step.halted()).isTrue();
    }

    @Test
    void irp576EntersEachRegionAtItsDeclaredInitialState() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton(Outer.START, Branch.FINISHED)
              .actions()
              .raiseOnEntry(LEFT, Branch.FINISHED, new Ev("seen"))
              .actions()
              .onEntry(LEFT, Branch.WHOLE, "enter whole")
              .transitions()
              .onMatching(RIGHT, Branch.WORKING, "seen", e -> "seen".equals(e.name()))
              .emit("pass")
              .internal()
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("enter whole", "pass");
      assertThat(step.configuration().toPlain())
          .isEqualTo(Map.of("outer", "P", "left", "FINISHED", "right", "WORKING"));
    }
  }

  @Nested
  class ParallelTransitions {
    @Test
    void irp403bRunsTheParallelStatesTransitionOnceBesideItsRegionsTransition() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .actions()
              .raiseOnEntry(OUTER, Outer.P, new Ev("event1"))
              .actions()
              .raiseOnEntry(OUTER, Outer.P, new Ev("event2"))
              .transitions()
              .onMatching(OUTER, Outer.P, "event1", e -> "event1".equals(e.name()))
              .emit("count")
              .internal()
              .transitions()
              .onMatching(LEFT, Branch.WORKING, "event2", e -> "event2".equals(e.name()))
              .emit("pass")
              .internal()
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("count", "pass");
    }

    @Test
    void irp403cLetsOneRegionsTransitionPreemptTheParallelStatesOwn() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .actions()
              .raiseOnEntry(OUTER, Outer.P, new Ev("event1"))
              .transitions()
              .onMatching(OUTER, Outer.P, "event1", e -> "event1".equals(e.name()))
              .emit("ancestor")
              .to(Outer.DONE)
              .transitions()
              .onMatching(LEFT, Branch.WORKING, "event1", e -> "event1".equals(e.name()))
              .emit("left")
              .internal()
              .transitions()
              .onMatching(RIGHT, Branch.WORKING, "any", _ -> true)
              .emit("count")
              .internal()
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("left", "count");
      assertThat(step.configuration().toPlain()).isEqualTo(INSIDE);
    }

    @Test
    void irp504ExitsAndEntersTheParallelStateAndItsRegionsWhenItsOwnTransitionIsExternal() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .actions()
              .onExit(OUTER, Outer.WRAP, "exit wrap")
              .actions()
              .onExit(OUTER, Outer.P, "exit P")
              .actions()
              .onExit(LEFT, Branch.WORKING, "exit left")
              .actions()
              .onExit(RIGHT, Branch.WORKING, "exit right")
              .actions()
              .onEntry(OUTER, Outer.P, "enter P")
              .actions()
              .onEntry(LEFT, Branch.WORKING, "enter left")
              .actions()
              .onEntry(RIGHT, Branch.WORKING, "enter right")
              .transitions()
              .onMatching(OUTER, Outer.P, "foo", e -> "foo".equals(e.name()))
              .emit("foo")
              .to(Outer.P)
              .build();

      Macrostep<String> step = chart.step(chart.configuration(INSIDE), "", new Ev("foo"));

      assertThat(step.effects())
          .containsExactly(
              "exit right", "exit left", "exit P", "foo", "enter P", "enter left", "enter right");
    }

    @Test
    void irp533ExitsTheParallelStateWhenItsInternalTransitionHasItAsTarget() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .actions()
              .onExit(OUTER, Outer.P, "exit P")
              .actions()
              .onExit(RIGHT, Branch.WORKING, "exit right")
              .transitions()
              .onMatching(OUTER, Outer.P, "foo", e -> "foo".equals(e.name()))
              .emit("act")
              .within(Outer.P)
              .build();

      Macrostep<String> step = chart.step(chart.configuration(INSIDE), "", new Ev("foo"));

      assertThat(step.effects()).containsExactly("exit right", "exit P", "act");
    }
  }

  @Nested
  class ParallelDone {
    @Test
    void irp417RaisesDoneForTheParallelStateWhenEveryRegionIsFinal() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .completion(done ->
                  new Ev(
                      done instanceof Completed.OfState s
                          ? "done." + s.region() + "." + s.state()
                          : "chart"))
              .transitions()
              .always(LEFT, Branch.WORKING)
              .to(Branch.FINISHED)
              .transitions()
              .always(RIGHT, Branch.WORKING)
              .to(Branch.FINISHED)
              .transitions()
              .onMatching(OUTER, Outer.P, "done", e -> "done.outer.P".equals(e.name()))
              .emit("done P")
              .to(Outer.DONE)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("done P");
      assertThat(step.configuration().toPlain()).isEqualTo(Map.of("outer", "DONE"));
    }

    @Test
    void parallelStateIsNotDoneWhileOneRegionIsNotFinal() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .completion(done -> new Ev(done instanceof Completed.OfState s ? s.state() : "chart"))
              .transitions()
              .onMatching(OUTER, Outer.P, "done", e -> "P".equals(e.name()))
              .emit("parallel done")
              .to(Outer.DONE)
              .build();

      Macrostep<String> step = chart.step(chart.configuration(INSIDE), "", new Ev("finishLeft"));

      assertThat(step.effects()).isEmpty();
      assertThat(step.configuration().get(LEFT)).isEqualTo(Branch.FINISHED);
    }

    @Test
    void irp570RaisesDoneForEachRegionBeforeTheParallelStatesOwn() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .completion(done ->
                  new Ev(
                      done instanceof Completed.OfState s
                          ? "done." + s.region() + "." + s.state()
                          : "chart"))
              .actions()
              .raiseOnEntry(OUTER, Outer.P, new Ev("finishLeft"))
              .actions()
              .raiseOnEntry(OUTER, Outer.P, new Ev("finishRight"))
              .transitions()
              .onMatching(OUTER, Outer.P, "left", e -> "done.left.WHOLE".equals(e.name()))
              .emit("left done")
              .internal()
              .transitions()
              .onMatching(OUTER, Outer.P, "right", e -> "done.right.WHOLE".equals(e.name()))
              .emit("right done")
              .internal()
              .transitions()
              .onMatching(OUTER, Outer.P, "parallel", e -> "done.outer.P".equals(e.name()))
              .emit("parallel done")
              .to(Outer.DONE)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("left done", "right done", "parallel done");
    }
  }

  @Nested
  class ParallelConfiguration {
    @Test
    void initialConfigurationHoldsTheRegionsOfTheParallelInitialState() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton(Outer.P, Branch.WHOLE).build();

      assertThat(chart.initial().toPlain()).isEqualTo(INSIDE);
    }

    @Test
    void configurationOmitsTheRegionsOfTheParallelStateThatIsNotActive() {
      Statechart<Ev, String, String> chart = TestParallelBuilder.skeleton().build();

      assertThat(chart.initial().toPlain()).isEqualTo(Map.of("outer", "START"));
    }

    @Test
    void configurationRefusesTheRegionOfTheParallelStateThatIsNotActive() {
      Statechart<Ev, String, String> chart = TestParallelBuilder.skeleton().build();
      Map<String, String> plain = Map.of("outer", "DONE", "left", "WORKING");

      assertThatThrownBy(() -> chart.configuration(plain))
          .isInstanceOfSatisfying(
              InvalidConfiguration.class,
              invalid ->
                  assertThat(invalid.problems()).containsExactly("region left is not active"));
    }

    @Test
    void configurationRequiresEveryRegionOfTheActiveParallelState() {
      Statechart<Ev, String, String> chart = TestParallelBuilder.skeleton().build();
      Map<String, String> plain = Map.of("outer", "P", "left", "WORKING");

      assertThatThrownBy(() -> chart.configuration(plain))
          .isInstanceOfSatisfying(
              InvalidConfiguration.class,
              invalid ->
                  assertThat(invalid.problems())
                      .containsExactly("region right has no known state, got null"));
    }

    @Test
    void inIsFalseForTheRegionWhoseParallelStateIsNotActive() {
      Statechart<Ev, String, String> chart =
          TestParallelBuilder.skeleton()
              .transitions()
              .onMatching(OUTER, Outer.START, "probe", e -> "probe".equals(e.name()))
              .whenActive(active -> active.in(LEFT, Branch.WORKING))
              .emit("probed")
              .internal()
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("probe"));

      assertThat(step.effects()).isEmpty();
    }
  }

  @Nested
  class ParallelValidation {
    @Test
    void parallelStateWithoutRegionsIsReported() {
      StatechartBuilder<Ev, String, String> builder =
          TestParallelBuilder.skeleton().states().parallel(OUTER, Outer.START);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems()).contains("parallel outer.START has no region"));
    }

    @Test
    void parallelStateThatIsCompoundIsReported() {
      StatechartBuilder<Ev, String, String> builder =
          TestParallelBuilder.skeleton().states().parallel(OUTER, Outer.WRAP, LEFT);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .contains("parallel outer.WRAP is compound, a choice or final"));
    }

    @Test
    void parallelStateNamingAnUnknownRegionIsReported() {
      StatechartBuilder<Ev, String, String> builder =
          TestParallelBuilder.skeleton()
              .states()
              .parallel(OUTER, Outer.START, new RegionId<>("ghost", Branch.class));

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .contains("parallel outer.START has unknown region ghost"));
    }

    @Test
    void regionClaimedByTwoParallelStatesIsReported() {
      StatechartBuilder<Ev, String, String> builder =
          TestParallelBuilder.skeleton().states().parallel(OUTER, Outer.START, LEFT);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid ->
                  assertThat(invalid.problems())
                      .contains("region left belongs to more than one parallel"));
    }

    @Test
    void regionInsideItselfIsReported() {
      StatechartBuilder<Ev, String, String> builder =
          TestParallelBuilder.skeleton().states().parallel(LEFT, Branch.WORKING, OUTER);

      assertThatThrownBy(builder::build)
          .isInstanceOfSatisfying(
              StatechartInvalid.class,
              invalid -> assertThat(invalid.problems()).contains("region outer is inside itself"));
    }

    @Test
    void parallelStateIsDrawnWithItsRegionsInside() {
      String drawn = TestParallelBuilder.skeleton().build().render();

      assertThat(drawn)
          .contains("state outer_P {", "state left {", "state right {", "outer_P : P")
          .doesNotContain("    --\n    state left");
    }
  }
}
