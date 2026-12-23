package dev.jagt.orchestrator.job.fault;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.GenerationMode;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class FaultScheduleProperties {

  private static final int DEPTH = 3;
  private static final int SEEDED_RUNS = 25;
  private static final List<FaultEndingModel> ALLOWED = new FaultSchedulesModel().allowed();

  @Property(generation = GenerationMode.EXHAUSTIVE)
  void eachNamedScheduleEndsAsItsLinePins(@ForAll("named") FaultCaseModel schedule) {
    try (FakeFaultWorld world = new FakeFaultWorld(schedule.seed())) {
      world.run(schedule.events());

      assertSoftly(soft -> {
        soft.assertThat(world.outcome())
            .as(world.told(schedule.toString()))
            .isEqualTo(schedule.pinned());
        soft.assertThat(world.trace().failures()).as(world.told(schedule.toString())).isEmpty();
      });
    }
  }

  @Property(generation = GenerationMode.EXHAUSTIVE)
  void eachAllowedEndingIsReachedByItsFaultsAlone(@ForAll("allowed") FaultEndingModel row) {
    try (FakeFaultWorld world = new FakeFaultWorld(0)) {
      world.runSettling(row.faults());

      assertThat(world.outcome()).as(world.told(row.toString())).isEqualTo(row.ending());
    }
  }

  @Property(generation = GenerationMode.EXHAUSTIVE, tries = 10_000)
  void everyScheduleUpToTheDepthEndsAsAllowedAsksOnlyScriptedPortsAndTellsEachThingOnce(
      @ForAll("schedules") List<FaultEventModel> faults) {
    try (FakeFaultWorld world = new FakeFaultWorld(0)) {
      world.runSettling(faults);

      assertSoftly(soft -> {
        soft.assertThat(world.outcome())
            .as(world.told(faults.toString()))
            .isIn(FaultEndingModel.endings(ALLOWED, faults));
        soft.assertThat(world.trace().failures()).as(world.told(faults.toString())).isEmpty();
        soft.assertThat(world.trace().tellings().toldTwice())
            .as(world.told(faults.toString()))
            .isEmpty();
      });
    }
  }

  @Property
  void scheduleRunTwiceUnderOneSeedTracesTheSameEvents(
      @ForAll long seed, @ForAll("schedules") List<FaultEventModel> faults) {
    List<String> first;
    try (FakeFaultWorld world = new FakeFaultWorld(seed)) {
      world.runSettling(faults);
      first = world.trace().lines();
    }
    try (FakeFaultWorld again = new FakeFaultWorld(seed)) {
      again.runSettling(faults);

      assertThat(again.trace().lines()).isEqualTo(first);
    }
  }

  @Property
  void noSeedEndsWithTaskNoClockSessionOrStopAccountsFor(
      @ForAll long seed, @ForAll("schedules") List<FaultEventModel> faults) {
    try (FakeFaultWorld world = new FakeFaultWorld(seed)) {
      world.runSettling(faults);

      assertThat(world.stuck()).as(world.told(faults.toString())).isEmpty();
    }
  }

  @Property(tries = SEEDED_RUNS)
  void everySeededRunHoldsTheInvariantsAfterEachStepAndSettles(@ForAll long seed) {
    List<FaultEventModel> steps = FaultRunModel.steps(seed);
    String replay = "seed " + seed + " steps " + steps;
    try (FakeFaultWorld world = new FakeFaultWorld(seed)) {
      world.runChecked(steps);
      world.runSettling(List.of());

      assertSoftly(soft -> {
        soft.assertThat(world.breaches()).as(world.told(replay)).isEmpty();
        soft.assertThat(world.trace().failures()).as(world.told(replay)).isEmpty();
        soft.assertThat(world.stuck()).as(world.told(replay)).isEmpty();
      });
    }
  }

  @Property(tries = SEEDED_RUNS)
  void aSeededRunReplayedFromItsSeedTracesTheSameEvents(@ForAll long seed) {
    List<String> first;
    try (FakeFaultWorld world = new FakeFaultWorld(seed)) {
      world.runChecked(FaultRunModel.steps(seed));
      first = world.trace().lines();
    }
    try (FakeFaultWorld again = new FakeFaultWorld(seed)) {
      again.runChecked(FaultRunModel.steps(seed));

      assertThat(again.trace().lines()).isEqualTo(first);
    }
  }

  @Provide
  Arbitrary<FaultCaseModel> named() {
    return Arbitraries.of(new FaultSchedulesModel().cases());
  }

  @Provide
  Arbitrary<FaultEndingModel> allowed() {
    return Arbitraries.of(ALLOWED);
  }

  @Provide
  Arbitrary<List<FaultEventModel>> schedules() {
    return Arbitraries.of(FaultEventModel.faults()).list().ofMaxSize(DEPTH);
  }
}
