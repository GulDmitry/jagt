package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import lombok.With;

@With
public record TestPointTaskBuilder(TaskStatus status) {

  public static TestPointTaskBuilder pointTask() {
    return new TestPointTaskBuilder(TaskStatus.APPROVED);
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", status).build();
  }
}
