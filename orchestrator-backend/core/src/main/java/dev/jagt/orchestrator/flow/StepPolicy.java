package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Duration;
import java.util.Optional;

/**
 * One step's row: how long a beat may stay silent, the retries, then the restarts a missed beat
 * earns before its named stop, and the reads a red result is given before it lands. A step with no
 * stop waits on a missed beat.
 */
record StepPolicy(ProgressStep step, Duration deadline, int retries, int restarts, int redReads) {

  static StepPolicy of(ProgressStep step, Budgets budgets) {
    Duration deadline = budgets.deadline(step);
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.SessionTurn turn -> new StepPolicy(turn, deadline, 1, 1, 1);
      case ProgressStep.Verifying verification -> new StepPolicy(verification, deadline, 1, 0, 1);
      case ProgressStep.HostRead read -> new StepPolicy(read, deadline, 0, 0, 1);
      case ProgressStep.InfraRerun rerun ->
          new StepPolicy(rerun, deadline, ProgressStep.InfraRerun.RERUNS, 0, 2);
      case ProgressStep.JudgeRound round -> new StepPolicy(round, deadline, 0, 0, 0);
      case ProgressStep.Deploy deploy -> new StepPolicy(deploy, deadline, 0, 0, 1);
    };
  }

  Optional<TaskStop> stop(long now) {
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.SessionTurn turn -> stopped(TaskStop.Trigger.SILENT, now);
      case ProgressStep.Verifying verification -> stopped(TaskStop.Trigger.UNCHANGED_FAILURE, now);
      case ProgressStep.HostRead read -> stopped(TaskStop.Trigger.CHECKS, now);
      case ProgressStep.InfraRerun rerun -> stopped(TaskStop.Trigger.INFRA, now);
      case ProgressStep.JudgeRound round -> Optional.empty();
      case ProgressStep.Deploy deploy -> stopped(TaskStop.Trigger.DEPLOY_UNREAD, now);
    };
  }

  private static Optional<TaskStop> stopped(TaskStop.Trigger trigger, long now) {
    return Optional.of(new TaskStop(trigger, now, trigger.reason()));
  }
}
