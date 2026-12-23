package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.time.Duration;

public record TestStalledPollTaskBuilder(Path root, long now) {

  public static TestStalledPollTaskBuilder stalledPollTask(Path root, long now) {
    return new TestStalledPollTaskBuilder(root, now);
  }

  public TaskState build() {
    return TaskStateBuilder.of(
            "alpha", root.resolve("ABC-1-alpha").toString(), TaskStatus.CI_POLLING)
        .mrUrl("https://host.example/mr/7")
        .standing(sb -> sb.lastActiveAt(now))
        .ticket(tb -> tb.alias("a1"))
        .round(rb -> rb.mrCreatedAt(now - Duration.ofDays(9).toMillis()).lastPolledAt(now))
        .build()
        .withChecks(c -> c.toBuilder().pipelineStatus("failed").build());
  }
}
