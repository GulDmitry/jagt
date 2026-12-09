package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestWatchdogTaskBuilder(
    TaskStatus status, @Nullable String message, AgentReport report, long lastActive) {

  public static TestWatchdogTaskBuilder watchedTask() {
    return new TestWatchdogTaskBuilder(TaskStatus.IN_PROGRESS, null, AgentReport.PLAIN, 1_000);
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", status)
        .standing(sb -> sb.message(message).report(report).lastActiveAt(lastActive))
        .ticket(tb -> tb.alias("a1"))
        .build();
  }
}
