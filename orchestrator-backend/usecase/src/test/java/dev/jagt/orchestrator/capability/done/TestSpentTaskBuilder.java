package dev.jagt.orchestrator.capability.done;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import dev.jagt.orchestrator.task.usage.Metered;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Map;
import lombok.With;

@With
public record TestSpentTaskBuilder(String worktree, Map<String, Long> sessionLogs) {

  public static TestSpentTaskBuilder spentTask() {
    return new TestSpentTaskBuilder("", Map.of());
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", worktree, TaskStatus.APPROVED)
        .gate(gate ->
            gate.metered(
                new Metered(null, new AgentSpend(TokenUsage.ofCall(30, 5, 20, 2.0), sessionLogs))))
        .build();
  }
}
