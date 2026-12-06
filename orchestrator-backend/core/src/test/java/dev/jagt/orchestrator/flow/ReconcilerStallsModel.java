package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.CHECKS;
import static dev.jagt.orchestrator.flow.ChartRegions.REPORT;
import static dev.jagt.orchestrator.flow.ChartRegions.REQUEST;
import static dev.jagt.orchestrator.flow.ChartRegions.STOP;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jgrapht.Graph;
import org.jgrapht.alg.cycle.CycleDetector;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;
import org.jgrapht.traverse.TopologicalOrderIterator;

final class ReconcilerStallsModel {

  private static final Set<TaskStatus> LANDING_FROM =
      EnumSet.of(TaskStatus.NEW, TaskStatus.IN_PROGRESS, TaskStatus.VERIFYING, TaskStatus.SHIPPING);

  private final Reconciler reconciler;
  private final ReconcilerFlightModel flight;
  private final ReconcilerStepsModel steps;
  private final ReconcilerMovesModel moves;

  ReconcilerStallsModel(
      Reconciler reconciler,
      ReconcilerFlightModel flight,
      ReconcilerStepsModel steps,
      ReconcilerMovesModel moves) {
    this.reconciler = reconciler;
    this.flight = flight;
    this.steps = steps;
    this.moves = moves;
  }

  List<String> stalls(ReconcilerRunModel run, Set<TaskStatus> known) {
    Graph<ReconcilerWorldModel, DefaultEdge> waiting =
        new DefaultDirectedGraph<>(DefaultEdge.class);
    run.silences()
        .forEach((from, to) -> {
          if (!goal(from, known) && !goal(to, known)) {
            waiting.addVertex(from);
            waiting.addVertex(to);
            waiting.addEdge(from, to);
          }
        });
    Set<ReconcilerWorldModel> cycling = new CycleDetector<>(waiting).findCycles();
    List<String> stalls =
        cycling.stream()
            .map(world -> ReconcilerRunModel.describe(world) + run.path(world))
            .sorted()
            .limit(ReconcilerBoundsModel.SHOWN)
            .collect(Collectors.toCollection(ArrayList::new));
    if (cycling.isEmpty()) {
      stalls.addAll(longest(run, waiting));
    }
    return stalls;
  }

  private List<String> longest(
      ReconcilerRunModel run, Graph<ReconcilerWorldModel, DefaultEdge> waiting) {
    Map<ReconcilerWorldModel, Integer> depth = new HashMap<>();
    new TopologicalOrderIterator<>(waiting)
        .forEachRemaining(world ->
            waiting
                .outgoingEdgesOf(world)
                .forEach(edge ->
                    depth.merge(
                        waiting.getEdgeTarget(edge), depth.getOrDefault(world, 0) + 1, Math::max)));
    return depth.entrySet().stream()
        .filter(entry -> entry.getValue() > ReconcilerBoundsModel.bound())
        .map(entry ->
            "past the bound: "
                + ReconcilerRunModel.describe(entry.getKey())
                + run.path(entry.getKey()))
        .limit(ReconcilerBoundsModel.SHOWN)
        .toList();
  }

  private boolean goal(ReconcilerWorldModel at, Set<TaskStatus> known) {
    if (landingOwed(at) && !known.contains(at.status())) {
      return false;
    }
    return over(at) || halted(at) || handedOver(at) || steps.offered(at, TaskAction.DEPLOY);
  }

  private static boolean over(ReconcilerWorldModel at) {
    return at.status() == TaskStatus.DONE
        || (at.status() == TaskStatus.DEPLOYED
            && !at.beats().containsKey(new ProgressStep.Deploy()));
  }

  private static boolean halted(ReconcilerWorldModel at) {
    return at.chart().get(STOP) != StopKind.NONE || at.chart().get(CHECKS) == ChecksPhase.UNREAD;
  }

  private boolean handedOver(ReconcilerWorldModel at) {
    Holder holder = reconciler.holder(flight.stored(at, 0));
    return holder == Holder.Fixed.ARBITER
        || (holder == Holder.Fixed.HUMAN && !moves.presses(at).isEmpty());
  }

  private static boolean landingOwed(ReconcilerWorldModel at) {
    return openAndUnstopped(at)
        && ReconcilerStepsModel.green(at)
        && LANDING_FROM.contains(at.status());
  }

  private static boolean openAndUnstopped(ReconcilerWorldModel at) {
    return at.chart().get(REQUEST) == RequestPhase.OPEN
        && !StatusSets.standsThroughRead(at.chart().get(REPORT))
        && at.chart().get(STOP) == StopKind.NONE;
  }
}
