package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.StepBeat;
import dev.jagt.statechart.Configuration;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The stored facts a decision reads: the chart, the last pipeline reads, the beats, and whether the
 * last listed read counted every thread resolved.
 */
record Stored(
    Configuration chart,
    Pipeline checks,
    Pipeline deploy,
    Map<ProgressStep, Beat> beats,
    boolean resolved) {

  private static @Nullable StepBeat storedBeat(ProgressStep step, TaskState task) {
    StepBeat stored = task.standing().beats().get(step.id());
    return step instanceof ProgressStep.Verifying ? VerificationBeat.current(task, stored) : stored;
  }

  /** A beat stored under an id no step has is not read. */
  static Stored of(TaskChart chart, TaskState task) {
    Map<ProgressStep, Beat> beats = new HashMap<>();
    ProgressStep.ALL.forEach(step -> {
      StepBeat stored = storedBeat(step, task);
      if (stored != null) {
        beats.put(
            step,
            new Beat(step, stored.since(), stored.lastAt(), stored.attempts(), stored.reds()));
      }
    });
    return new Stored(
        chart.configuration(task),
        Pipeline.of(task.checks().read()),
        task.work().deploymentOrNone().heldByRedPipeline() ? Pipeline.RED : Pipeline.UNKNOWN,
        beats,
        task.checks().resolved());
  }
}
