package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;

/**
 * What jagt does for one kind of step in flight when its row calls for a rerun, retry or restart.
 */
public interface StepEffect {

  ProgressStep step();

  void rerun(String taskId);

  void retry(String taskId);

  void restart(String taskId);
}
