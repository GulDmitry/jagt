package dev.jagt.orchestrator.flow.repo;

import dev.jagt.orchestrator.task.TaskState;

/** The request region's states: no review request, some open, or every one merged. */
public enum RequestPhase {
  NONE,
  OPEN,
  MERGED;

  public static RequestPhase of(TaskState task) {
    if (!task.placement().hasReviewRequest()) {
      return NONE;
    }
    return task.placement().requestsMerged() ? MERGED : OPEN;
  }
}
