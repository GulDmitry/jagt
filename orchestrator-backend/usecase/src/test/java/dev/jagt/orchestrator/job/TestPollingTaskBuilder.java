package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestPollingTaskBuilder(
    TaskStatus status,
    @Nullable String mrUrl,
    boolean autoReview,
    long mrCreatedAt,
    long lastPolledAt,
    String worktree) {

  public static TestPollingTaskBuilder pollingTask() {
    return new TestPollingTaskBuilder(TaskStatus.CI_POLLING, "http://mr/1", true, 0, 0, "/wt");
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", worktree, status)
        .repos(List.of(TaskRepo.of("proj", worktree).withMrUrl(mrUrl)))
        .round(rb -> rb.autoReview(autoReview).mrCreatedAt(mrCreatedAt).lastPolledAt(lastPolledAt))
        .build();
  }
}
