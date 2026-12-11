package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;

public record TestReviewPendingTaskBuilder() {

  public static TestReviewPendingTaskBuilder reviewPendingTask() {
    return new TestReviewPendingTaskBuilder();
  }

  public TaskState build(Path worktree) {
    return aliasedTask("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
  }
}
