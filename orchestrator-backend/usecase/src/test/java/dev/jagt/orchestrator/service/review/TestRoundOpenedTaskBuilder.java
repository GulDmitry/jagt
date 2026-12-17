package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;

public record TestRoundOpenedTaskBuilder(Path worktree) {

  public static TestRoundOpenedTaskBuilder roundOpenedTask(Path worktree) {
    return new TestRoundOpenedTaskBuilder(worktree);
  }

  public TaskState build() {
    return TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
        .round(rb -> rb.mrCreatedAt(2_000))
        .build();
  }
}
