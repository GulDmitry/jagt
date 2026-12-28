package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.role.RoundLead;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StepBeat;
import dev.jagt.statechart.Configuration;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The stored facts a decision reads: the chart, the last pipeline reads, the beats, whether the
 * last listed read counted every thread resolved, any stop fact the row still owes, and the right a
 * read round leads to.
 */
record Stored(
    Configuration chart,
    Pipeline checks,
    Pipeline deploy,
    Map<ProgressStep, Beat> beats,
    boolean resolved,
    @Nullable TaskStop pendingStop,
    RoundLead lead) {

  private static @Nullable StepBeat storedBeat(ProgressStep step, TaskState task) {
    StepBeat stored = task.standing().beats().get(step.id());
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.Verifying _ -> VerificationBeat.current(task, stored);
      case ProgressStep.JudgeRound _ -> JudgeRoundBeat.current(task, stored);
      case ProgressStep.SessionTurn _,
          ProgressStep.HostRead _,
          ProgressStep.InfraRerun _,
          ProgressStep.Deploy _ ->
          stored;
    };
  }

  private static boolean redDeploy(Deployment deployment) {
    return deployment.heldByRedPipeline() || deployment.redPending();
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
        redDeploy(task.work().deploymentOrNone()) ? Pipeline.RED : Pipeline.UNKNOWN,
        beats,
        task.checks().resolved(),
        task.standing().pendingStop(),
        RoundLead.of(task));
  }
}
