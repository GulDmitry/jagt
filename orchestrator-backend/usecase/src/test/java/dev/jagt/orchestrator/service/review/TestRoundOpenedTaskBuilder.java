package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;

public record TestRoundOpenedTaskBuilder(Path worktree) {

  public static TestRoundOpenedTaskBuilder roundOpenedTask(Path worktree) {
    return new TestRoundOpenedTaskBuilder(worktree);
  }

  public TaskState build() {
    return TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
        .round(rb -> rb.mrCreatedAt(2_000))
        .build();
  }

  public TaskState buildOnRequest() {
    return TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
        .repos(List.of(new TaskRepo("api", worktree.toString(), "git@h:api.git", "http://mr/1")))
        .round(rb -> rb.mrCreatedAt(2_000))
        .build();
  }
}
