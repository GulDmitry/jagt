package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;

public record TestForeignRemoteTaskBuilder() {

  public static TestForeignRemoteTaskBuilder foreignRemoteTask() {
    return new TestForeignRemoteTaskBuilder();
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
        .repos(List.of(new TaskRepo("proj", "/wt", "git@host:team/proj.git", null)))
        .ticket(tb -> tb.alias("a1"))
        .build();
  }
}
