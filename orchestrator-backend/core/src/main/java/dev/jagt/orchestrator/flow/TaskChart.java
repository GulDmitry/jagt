package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.PLAN;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.statechart.Configuration;
import dev.jagt.statechart.Macrostep;
import dev.jagt.statechart.Statechart;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The task's statechart: the lifecycle region and the regions of {@link ProgressRegions}, {@link
 * ReportRegions}, {@link SessionRegions}, {@link DeliveryRegions}, {@link RequestRegions} and
 * {@link CheckRegions}, composed with the roles' own.
 */
public final class TaskChart {

  private final Composition composition;
  private final Statechart<TaskMove, ChartFacts, TaskEffect> chart;
  private final Map<TaskStatus, Configuration> starts;

  public TaskChart(Composition composition) {
    this.composition = composition;
    this.chart = ChartAssembly.assemble(composition, this);
    starts =
        Arrays.stream(TaskStatus.values())
            .collect(
                Collectors.toUnmodifiableMap(
                    status -> status,
                    status ->
                        ChartConfigurations.configurationOf(
                            chart, composition, Phases.at(status))));
  }

  Statechart<TaskMove, ChartFacts, TaskEffect> chart() {
    return chart;
  }

  Composition composition() {
    return composition;
  }

  /**
   * What {@code move} does to a task standing at {@code phases}, in order; empty where no edge
   * takes it, which a declared class says is meant ({@link #unclassified} says where none is).
   */
  List<TaskEffect> effects(Phases phases, TaskMove move) {
    return step(phases, move).effects();
  }

  /** Where {@code move}'s kind has no class for a task standing at {@code phases}. */
  List<String> unclassified(Phases phases, TaskMove move) {
    return chart.unclassified(
        ChartConfigurations.configurationOf(chart, composition, phases), move);
  }

  /**
   * The configuration {@code move} leaves a task standing at {@code phases} in, with the effects it
   * took.
   */
  Macrostep<TaskEffect> step(Phases phases, TaskMove move) {
    return chart.step(
        ChartConfigurations.configurationOf(chart, composition, phases), phases.facts(move), move);
  }

  /** As above, for a press by {@code origin}. */
  boolean offers(TaskStatus status, TaskAction action, Facts facts, @Nullable ActionOrigin origin) {
    return chart.takes(
        LIFECYCLE,
        Objects.requireNonNull(starts.get(status)),
        new ChartFacts(false, Map.of(), facts, origin),
        new TaskMove.Offers(action));
  }

  /** Whether a plan gate standing at {@code plan} lets {@code asked} approve it. */
  boolean takesApproval(PlanGate plan, TaskMove.ApprovalAsked asked) {
    Phases phases = Phases.at(TaskStatus.PLAN_PENDING, plan);
    return chart.takes(
        PLAN,
        ChartConfigurations.configurationOf(chart, composition, phases),
        phases.facts(),
        asked);
  }

  Configuration configuration(TaskState task) {
    return ChartConfigurations.configurationOf(chart, composition, Phases.of(task));
  }

  /**
   * Where {@code move} leads a task at {@code from}, or empty where the chart has no edge for it.
   */
  Optional<TaskStatus> land(TaskStatus from, TaskMove move) {
    return effects(Phases.at(from), move).stream()
        .filter(TaskEffect.Lands.class::isInstance)
        .map(effect -> ((TaskEffect.Lands) effect).to())
        .findFirst();
  }

  /** As above, for a task whose plan gate stands at {@code plan}. */
  Optional<TaskStatus> land(TaskStatus from, PlanGate plan, TaskMove move) {
    return effects(Phases.at(from, plan), move).stream()
        .filter(TaskEffect.Lands.class::isInstance)
        .map(effect -> ((TaskEffect.Lands) effect).to())
        .findFirst();
  }
}
