package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;

public record TestWebWithoutRequestTaskBuilder(TaskRepo api) {

  public static TestWebWithoutRequestTaskBuilder webWithoutRequestTask(TaskRepo api) {
    return new TestWebWithoutRequestTaskBuilder(api);
  }

  public TaskState build() {
    return TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
        .repos(List.of(api, new TaskRepo("web", "/web-wt", "git@host:g/web.git", null)))
        .ticket(tb -> tb.alias("a1"))
        .build();
  }
}
