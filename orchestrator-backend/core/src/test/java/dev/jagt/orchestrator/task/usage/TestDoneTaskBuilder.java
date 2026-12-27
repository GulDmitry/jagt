package dev.jagt.orchestrator.task.usage;

import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;

public record TestDoneTaskBuilder(String id, long finishedAt, List<StatusChange> history) {

  public static TestDoneTaskBuilder doneTask(String id, long finishedAt, StatusChange... history) {
    return new TestDoneTaskBuilder(id, finishedAt, List.of(history));
  }

  public FinishedTask build() {
    return FinishedTask.of(
        id,
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
            .standing(sb -> sb.history(history))
            .build(),
        finishedAt);
  }
}
