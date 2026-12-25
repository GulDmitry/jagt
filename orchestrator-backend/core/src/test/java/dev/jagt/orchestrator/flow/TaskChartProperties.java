package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.statechart.Configuration;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.GenerationMode;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class TaskChartProperties {

  private static final TaskChart CHART = new TaskChart(Composition.builtIn());
  private static final ChartEdgeScannerModel SCANNER = new ChartEdgeScannerModel(CHART);

  @Example
  void everyEdgeTheChartDrawsIsFiredByTheMovesTheChartKnows() {
    Set<String> fired = new ChartExplorerModel(CHART).fired();

    assertThat(fired)
        .containsExactlyInAnyOrderElementsOf(new ChartDrawnEdgesModel(CHART).declared());
  }

  @Example
  void everyKindOfMoveHasClassInEveryStateTheChartCanReach() {
    Set<String> unclassified = new ChartExplorerModel(CHART).walk().unclassified();

    assertThat(unclassified).isEmpty();
  }

  @Example
  void planGateStandsShutOnlyWhereNoRoundIsReportedYet() {
    Set<String> shutAt =
        new ChartExplorerModel(CHART)
            .walkFromCreation().reached().stream()
                .filter(states -> !"OPEN".equals(states.get("plan")))
                .map(states -> states.get("lifecycle"))
                .collect(Collectors.toCollection(TreeSet::new));

    assertThat(shutAt).isSubsetOf("NEW", "PLAN_PENDING", "IN_PROGRESS");
  }

  @Example
  void everyKindOfMoveTheChartTakesHasAnInstanceToDriveIt() {
    Set<Class<?>> built =
        new ChartExplorerModel(CHART)
            .moves().stream().map(Object::getClass).collect(Collectors.toSet());

    assertThat(ChartMoveUniverseModel.leaves(TaskMove.class)).isSubsetOf(built);
  }

  @Example
  void everyActionMeetsEveryOutcomeAmongTheMovesTheChartKnows() {
    Set<TaskMove> ran =
        new ChartExplorerModel(CHART)
            .moves().stream().filter(TaskMove.Ran.class::isInstance).collect(Collectors.toSet());

    assertThat(ran).hasSize(TaskAction.values().length * Outcome.Kind.values().length);
  }

  @Property(generation = GenerationMode.EXHAUSTIVE)
  void everyLifecycleEdgeLandsWhereTheChartNamesIt(@ForAll("edges") ChartEdgeModel edge) {
    Configuration after =
        CHART.step(SCANNER.phasesAt(edge), ChartMoveNamesModel.moveFor(edge)).configuration();

    assertThat(after.toPlain()).containsEntry("lifecycle", edge.to().name());
  }

  @Property
  void walkOverEdgesLeavingEachStatusLandsOnEachEdgesTarget(
      @ForAll("choices") List<Integer> choices) {
    Configuration standing = CHART.chart().initial();
    for (int choice : choices) {
      TaskStatus at =
          TaskStatus.valueOf(Objects.requireNonNull(standing.toPlain().get("lifecycle")));
      List<ChartEdgeModel> leaving =
          SCANNER.lifecycleEdges().stream()
              .filter(edge -> edge.from() == at)
              .filter(edge -> !"acceptance round declined".equals(edge.label()))
              .filter(edge -> !ChartEdgeModel.ALWAYS.equals(edge.label()))
              .toList();
      ChartEdgeModel taken = leaving.get(choice % leaving.size());

      standing =
          CHART
              .chart()
              .step(standing, Phases.at(at).facts(), ChartMoveNamesModel.moveNamed(taken.label()))
              .configuration();

      assertThat(standing.toPlain()).containsEntry("lifecycle", taken.to().name());
    }
  }

  @Provide
  Arbitrary<ChartEdgeModel> edges() {
    return Arbitraries.of(SCANNER.lifecycleEdges());
  }

  @Provide
  Arbitrary<List<Integer>> choices() {
    return Arbitraries.integers().between(0, 1_000).list().ofMinSize(1).ofMaxSize(12);
  }
}
