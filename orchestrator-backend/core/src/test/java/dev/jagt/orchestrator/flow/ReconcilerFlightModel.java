package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.CHECKS;

import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.role.RoundLead;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ReconcilerFlightModel {

  private final TaskChart chart;
  private final Reconciler reconciler;

  ReconcilerFlightModel(TaskChart chart, Reconciler reconciler) {
    this.chart = chart;
    this.reconciler = reconciler;
  }

  ReconcilerWorldModel start() {
    List<Pipeline> unread = List.of(Pipeline.UNKNOWN, Pipeline.UNKNOWN);
    return reflight(
        new ReconcilerWorldModel(chart.chart().initial(), Pipeline.UNKNOWN, unread, Map.of(), 0));
  }

  Stored stored(ReconcilerWorldModel world, long lastAt) {
    Map<ProgressStep, Beat> beats = new HashMap<>();
    world
        .beats()
        .forEach((step, attempts) -> beats.put(step, new Beat(step, 0, lastAt, attempts, 0)));
    ProgressStep deploy = new ProgressStep.Deploy();
    Beat last = beats.getOrDefault(deploy, new Beat(deploy, 0, lastAt, 0, 0));
    if (world.deployReds() > 0) {
      beats.put(deploy, new Beat(deploy, 0, lastAt, last.attempts(), world.deployReds()));
    }
    return new Stored(
        world.chart(), world.checks(), world.deploy(), beats, true, null, RoundLead.SHIP);
  }

  ReconcilerWorldModel reflight(ReconcilerWorldModel world) {
    Map<ProgressStep, Integer> beats = new HashMap<>();
    reconciler
        .inFlight(stored(world, 0))
        .forEach(step -> beats.put(step, world.beats().getOrDefault(step, 0)));
    boolean read = world.chart().get(CHECKS) == ChecksPhase.READ;
    boolean deployed = world.status() == TaskStatus.DEPLOYED;
    return new ReconcilerWorldModel(
            world.chart(),
            read ? world.checks() : Pipeline.UNKNOWN,
            world.targets(),
            Map.copyOf(beats),
            deployed ? world.deployReds() : 0)
        .withTargets(target -> deployed ? target : Pipeline.UNKNOWN);
  }
}
