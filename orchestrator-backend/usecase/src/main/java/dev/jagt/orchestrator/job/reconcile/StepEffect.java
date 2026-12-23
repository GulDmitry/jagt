package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.task.stop.TaskStop;

/**
 * What jagt does for one kind of step in flight when its row calls for a rerun, retry or restart.
 */
public interface StepEffect {

  ProgressStep step();

  void rerun(String taskId);

  void retry(String taskId);

  void restart(String taskId);

  /** The step's failure repeats one already relayed. */
  default void repeated(String taskId) {}

  /**
   * The step's row ended by handing the task on, from the stay that began at {@code statusSince}.
   */
  default void handBack(String taskId, long statusSince) {}

  /** What a task standing as its facts say calls for from the step's kind, whatever its beat. */
  default void settled(String taskId) {}

  /** What the step's kind reads for a task stopped on a stop its read ends, on its own beat. */
  default void held(String taskId) {}

  /** The evidence {@code stop} is written with, its row's own words where the step adds none. */
  default String evidence(String taskId, TaskStop stop) {
    return stop.evidence();
  }
}
