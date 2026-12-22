package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.task.TaskStatus.DONE;
import static dev.jagt.orchestrator.task.TaskStatus.NEW;

import dev.jagt.statechart.Statechart;
import dev.jagt.statechart.StatechartBuilder;
import java.util.Set;

/** Every region of the task chart declared on one builder. */
final class ChartAssembly {

  private ChartAssembly() {}

  static Statechart<TaskMove, ChartFacts, TaskEffect> assemble(
      Composition composition, TaskChart owner) {
    StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart = Statechart.builder();
    ProgressRegions progress =
        new ProgressRegions(composition, new ChartTargets(owner)::planMayComeFirst);
    final DeliveryRegions delivery = new DeliveryRegions(owner::land);
    chart.states().region(LIFECYCLE, NEW, Set.of(DONE));
    progress.stops(chart);
    progress.plans(chart);
    ReportRegions.says(chart);
    progress.turns(chart);
    delivery.deploys(chart);
    delivery.gits(chart);
    delivery.repos(chart);
    RequestRegions.requests(chart);
    CheckRegions.checks(chart);
    CheckRegions.approvals(chart);
    CheckRegions.infras(chart);
    composition.roles().forEach(role -> role.declareRegion(chart, owner::land));
    new SessionRegions(composition).sessions(chart);
    LifecycleEdges.ran(chart);
    TaskOffers.declare(chart, LIFECYCLE);
    ReportEdges.reports(chart);
    LifecycleEdges.settles(chart);
    ReportEdges.conflicts(chart);
    composition.roles().forEach(role -> role.declareLifecycleEdge(chart));
    ReportEdges.verification(chart);
    WrittenEdges.declare(chart);
    MoveClasses.declare(chart);
    return chart.build();
  }
}
