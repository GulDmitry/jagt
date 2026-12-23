package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import java.time.Duration;

public record TestPastPollWindowTaskBuilder(TaskStateBuilder task, long now) {

  public static TestPastPollWindowTaskBuilder pastPollWindow(TaskStateBuilder task, long now) {
    return new TestPastPollWindowTaskBuilder(task, now);
  }

  public TaskState build() {
    return task.round(rb -> rb.mrCreatedAt(now - Duration.ofDays(9).toMillis()).lastPolledAt(now))
        .build();
  }
}
