package dev.jagt.orchestrator.job.conflict;

import dev.jagt.orchestrator.flow.deploy.ConflictEnding;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.task.TaskState;

/** The read behind one {@link ConflictEnding}, run on a task standing in a deploy conflict. */
interface ConflictRead {

  ConflictEnding ending();

  Result read(String taskId, TaskState task);

  /**
   * Whether the read may have changed the task, so a later read must see it again, and the cause it
   * could not read with; blank where it could.
   */
  record Result(boolean changed, String failure) {

    static Result unchanged() {
      return new Result(false, "");
    }

    static Result of(boolean changed) {
      return new Result(changed, "");
    }

    static Result failed(String cause) {
      return new Result(false, cause);
    }

    static JobOutcome outcomeOf(String failure) {
      return failure.isBlank() ? JobOutcome.ran() : JobOutcome.faulted(failure);
    }
  }
}
