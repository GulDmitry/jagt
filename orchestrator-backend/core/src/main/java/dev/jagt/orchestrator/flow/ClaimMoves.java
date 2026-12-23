package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Standing;

/** The moves of a headless role's claim: the task put back to what it held before or after. */
public final class ClaimMoves {

  /**
   * {@code task} with the status and stored parts {@code saved} holds, written back as one move.
   */
  public TaskState restored(TaskState task, Standing.PendingClaim.Saved saved, long now) {
    return saved.restorePartsTo(task.withStatus(saved.status(), saved.message(), now));
  }
}
