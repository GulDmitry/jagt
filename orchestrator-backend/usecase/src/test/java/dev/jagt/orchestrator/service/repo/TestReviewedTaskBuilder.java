package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;

public record TestReviewedTaskBuilder(String project, String worktree, String mrUrl) {

  public static TestReviewedTaskBuilder reviewedTask() {
    return new TestReviewedTaskBuilder("proj", "/wt", "http://mr/1");
  }

  public TaskState build() {
    return TaskStateBuilder.of(project, worktree, TaskStatus.REVIEWED)
        .repos(List.of(TaskRepo.of(project, worktree).withMrUrl(mrUrl)))
        .build();
  }
}
