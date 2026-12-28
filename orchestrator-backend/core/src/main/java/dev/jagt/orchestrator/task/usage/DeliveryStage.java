package dev.jagt.orchestrator.task.usage;

import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import java.util.OptionalLong;

/** A stage a finished task passes on its way to market. */
public enum DeliveryStage {
  TAKEN("taken"),
  REQUEST("request"),
  APPROVED("approved"),
  DEPLOYED("deployed"),
  DONE("done");

  private final String label;

  DeliveryStage(String label) {
    this.label = label;
  }

  public String label() {
    return label;
  }

  /**
   * From the task's first step to its first entry into this stage; empty where it never stood in
   * it. Done is the retirement, which no step records: the whole time the task took.
   */
  public OptionalLong elapsed(FinishedTask task) {
    if (this == DONE) {
      return task.tookMillis() > 0 ? OptionalLong.of(task.tookMillis()) : OptionalLong.empty();
    }
    List<StatusChange> history = task.course().history();
    return history.stream()
        .filter(step -> entered(step.status()))
        .mapToLong(step -> step.at() - history.getFirst().at())
        .findFirst();
  }

  private boolean entered(TaskStatus status) {
    return switch (this) {
      case TAKEN -> status.inProgress();
      case REQUEST -> status.pollingCi();
      case APPROVED -> status.approved();
      case DEPLOYED -> status.deployed();
      case DONE -> false;
    };
  }
}
