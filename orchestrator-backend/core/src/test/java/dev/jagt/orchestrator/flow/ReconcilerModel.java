package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;

final class ReconcilerModel {

  private final Reconciler reconciler;
  private final ReconcilerFlightModel flight;
  private final ReconcilerSafetyModel safety;
  private final ReconcilerLandingModel landing;
  private final ReconcilerStepsModel steps;
  private final ReconcilerMovesModel moves;
  private final ReconcilerStallsModel stalls;

  ReconcilerModel(TaskChart chart, Arbiter.Profile profile) {
    reconciler = new Reconciler(chart, profile, Budgets.uniform(ReconcilerBoundsModel.BEAT));
    steps = new ReconcilerStepsModel(chart);
    flight = new ReconcilerFlightModel(chart, reconciler);
    safety = new ReconcilerSafetyModel(reconciler, flight, steps);
    landing = new ReconcilerLandingModel(chart, reconciler, steps);
    moves = new ReconcilerMovesModel(steps);
    stalls = new ReconcilerStallsModel(reconciler, flight, steps, moves);
  }

  ReconcilerRunModel explore() {
    Map<ReconcilerWorldModel, ReconcilerRunModel.@Nullable Arrival> reached = new LinkedHashMap<>();
    Map<ReconcilerWorldModel, ReconcilerWorldModel> silences = new HashMap<>();
    Deque<ReconcilerWorldModel> frontier = new ArrayDeque<>();
    ReconcilerWorldModel start = flight.start();
    reached.put(start, null);
    frontier.add(start);
    ReconcilerRunModel run =
        new ReconcilerRunModel(reached, silences, new ArrayList<>(), new TreeSet<>());
    while (!frontier.isEmpty()) {
      ReconcilerWorldModel at = frontier.poll();
      silences.put(at, tick(run, at, true, "silence"));
      enqueue(run, frontier, at, silences.get(at), "silence");
      for (ReconcilerEnvironmentMoveModel move : moves.moves(at)) {
        ReconcilerWorldModel moved = move.apply(steps, run, at);
        enqueue(run, frontier, at, tick(run, moved, false, move.label()), move.label());
      }
    }
    return run;
  }

  List<String> stalls(ReconcilerRunModel run, Set<TaskStatus> known) {
    return stalls.stalls(run, known);
  }

  private static void enqueue(
      ReconcilerRunModel run,
      Deque<ReconcilerWorldModel> frontier,
      ReconcilerWorldModel from,
      ReconcilerWorldModel to,
      String move) {
    if (!run.reached().containsKey(to)) {
      run.reached().put(to, new ReconcilerRunModel.Arrival(from, move));
      frontier.add(to);
    }
  }

  private ReconcilerWorldModel tick(
      ReconcilerRunModel run, ReconcilerWorldModel at, boolean aging, String after) {
    long now = aging ? ReconcilerBoundsModel.BEAT.toMillis() : 0;
    Decision decision = reconciler.decide(flight.stored(at, 0), now);
    safety.safety(run, at, decision, after);
    if (aging) {
      ReconcilerSafetyModel.tabled(run, decision);
    }
    ReconcilerWorldModel next = flight.reflight(decided(run, at, decision));
    safety.restarted(run, at, next, decision, now);
    return next;
  }

  private ReconcilerWorldModel decided(
      ReconcilerRunModel run, ReconcilerWorldModel at, Decision decision) {
    return switch (decision) {
      case null -> throw new IllegalArgumentException("decision");
      case Decision.Stay stay -> at;
      case Decision.Land land -> landing.landed(run, at, land.move());
      case Decision.Rerun rerun -> at.rerun();
      case Decision.Repeat repeat ->
          steps.stepped(
              run,
              at,
              new TaskMove.StopSet(
                  new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 0, "repeated failure")),
              ActionOrigin.JAGT);
      case Decision.Retry retry -> at.bumped(retry.step()).retried(retry.step());
      case Decision.Restart restart -> at.bumped(restart.step());
      case Decision.Stop stop ->
          steps.stepped(run, at, new TaskMove.StopSet(stop.stop()), ActionOrigin.JAGT);
    };
  }
}
