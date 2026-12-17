package dev.jagt.orchestrator.capability.repo;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;

public record TestRegistryRequestTaskBuilder() {

  public static TestRegistryRequestTaskBuilder registryRequestTask() {
    return new TestRegistryRequestTaskBuilder();
  }

  public TaskState build() {
    return TaskStateBuilder.of("api", "/wt/ABC-7-api", TaskStatus.IN_PROGRESS)
        .ticket(tb -> tb.alias("a1"))
        .work(wb -> wb.repoRequest("registry"))
        .build();
  }
}
