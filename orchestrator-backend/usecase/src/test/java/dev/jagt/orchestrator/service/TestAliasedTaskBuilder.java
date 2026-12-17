package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;

public record TestAliasedTaskBuilder(String project, String worktree, TaskStatus status) {

  public static TestAliasedTaskBuilder aliasedTask(
      String project, String worktree, TaskStatus status) {
    return new TestAliasedTaskBuilder(project, worktree, status);
  }

  public TaskState build() {
    return TaskStateBuilder.of(project, worktree, status).ticket(tb -> tb.alias("a1")).build();
  }
}
