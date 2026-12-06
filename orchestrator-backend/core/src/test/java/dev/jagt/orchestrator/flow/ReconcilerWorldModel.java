package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.LIFECYCLE;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.statechart.Configuration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** {@code checks} keeps a round's worst verdict alone: the next round reads both requests again. */
record ReconcilerWorldModel(
    Configuration chart,
    Pipeline checks,
    List<Pipeline> targets,
    Map<ProgressStep, Integer> beats,
    int deployReds) {

  TaskStatus status() {
    return chart.get(LIFECYCLE);
  }

  Pipeline deploy() {
    return worst(targets.stream());
  }

  static Pipeline worst(Stream<Pipeline> said) {
    return said.min(Comparator.comparingInt(Pipeline::severity)).orElseThrow();
  }

  ReconcilerWorldModel withChart(Configuration next) {
    return new ReconcilerWorldModel(next, checks, targets, beats, deployReds);
  }

  ReconcilerWorldModel withChecks(Pipeline read) {
    return new ReconcilerWorldModel(chart, read, targets, beats, deployReds);
  }

  ReconcilerWorldModel withTargets(UnaryOperator<Pipeline> change) {
    return new ReconcilerWorldModel(
        chart, checks, targets.stream().map(change).sorted().toList(), beats, deployReds);
  }

  ReconcilerWorldModel withTarget(int index, Pipeline read) {
    List<Pipeline> next = new ArrayList<>(targets);
    next.set(index, read);
    return new ReconcilerWorldModel(
        chart, checks, next.stream().sorted().toList(), beats, deployReds);
  }

  ReconcilerWorldModel retried(ProgressStep step) {
    return step instanceof ProgressStep.Deploy
        ? withTargets(target -> target == Pipeline.GREEN ? target : Pipeline.RUNNING)
        : this;
  }

  ReconcilerWorldModel rerun() {
    return new ReconcilerWorldModel(chart, checks, targets, beats, deployReds + 1)
        .withTargets(target -> target == Pipeline.GREEN ? target : Pipeline.RUNNING);
  }

  ReconcilerWorldModel bumped(ProgressStep step) {
    Map<ProgressStep, Integer> bumped = new HashMap<>(beats);
    bumped.merge(step, 1, Integer::sum);
    return new ReconcilerWorldModel(chart, checks, targets, Map.copyOf(bumped), deployReds);
  }
}
