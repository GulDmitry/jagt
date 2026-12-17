package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.turn.StepBeat;

/**
 * The infra rerun's beat stands while a rerun is armed: it is due at the armed time, carries the
 * reruns already sent since the last lift as its attempts, and ends once that rerun is sent or
 * cleared.
 */
final class InfraRerunBeat {

  private static final String STEP = new ProgressStep.InfraRerun().id();

  private InfraRerunBeat() {}

  static TaskState armed(TaskState task) {
    return InfraRetry.pending(task.checks().infraRetries())
        .map(retry -> {
          int sent =
              InfraRetry.sentSince(task.checks().infraRetries(), task.round().trailOrNone()).size();
          return task.withStanding(s ->
              s.withBeat(STEP, new StepBeat(retry.at(), retry.at(), sent, 0, retry.pipelineUrl())));
        })
        .orElse(task);
  }

  static TaskState ended(TaskState task) {
    return task.withStanding(s -> s.withoutBeat(STEP));
  }
}
