package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.time.Duration;

public record TestStalledPollTaskBuilder(Path root, long now) {

  public static TestStalledPollTaskBuilder stalledPollTask(Path root, long now) {
    return new TestStalledPollTaskBuilder(root, now);
  }

  public TaskState build() {
    return TaskState.builder("alpha", root.resolve("ABC-1-alpha").toString(), TaskStatus.CI_POLLING)
        .alias("a1")
        .lastActiveAt(now)
        .mrUrl("https://host.example/mr/7")
        .mrCreatedAt(now - Duration.ofDays(9).toMillis())
        .pipelineStatus("failed")
        .lastPolledAt(now)
        .build();
  }
}
