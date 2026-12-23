package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Standing;

/** A headless role's claim undone: the task put back to what it held before or after. */
final class ClaimRestore {

  private ClaimRestore() {}

  /**
   * {@code task} with the status and stored parts {@code saved} holds, written back as one move.
   */
  static TaskState of(TaskState task, Standing.PendingClaim.Saved saved, long now) {
    return saved.restorePartsTo(task.withStatus(saved.status(), saved.message(), now));
  }
}
