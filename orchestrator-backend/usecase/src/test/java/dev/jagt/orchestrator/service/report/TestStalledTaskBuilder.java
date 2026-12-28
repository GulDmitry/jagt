package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;

public record TestStalledTaskBuilder() {

  public static TestStalledTaskBuilder stalledTask() {
    return new TestStalledTaskBuilder();
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
        .work(wb ->
            wb.stop(
                new TaskStop(
                    TaskStop.Trigger.STALLED,
                    1L,
                    "same round",
                    "https://gitlab/x/-/merge_requests/1",
                    null,
                    null)))
        .build();
  }
}
