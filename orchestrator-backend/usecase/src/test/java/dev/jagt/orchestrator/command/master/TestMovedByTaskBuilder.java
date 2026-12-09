package dev.jagt.orchestrator.command.master;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;

public record TestMovedByTaskBuilder(TaskStatus movedTo, ActionOrigin by) {

  public static TestMovedByTaskBuilder doneAfterMoveTo(TaskStatus movedTo, ActionOrigin by) {
    return new TestMovedByTaskBuilder(movedTo, by);
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
        .standing(sb -> sb.history(List.of(new StatusChange(movedTo, 1L, by))))
        .build();
  }
}
