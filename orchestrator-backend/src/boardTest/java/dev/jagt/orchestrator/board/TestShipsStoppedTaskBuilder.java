package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.stop.TaskStop;

public record TestShipsStoppedTaskBuilder(TaskStateBuilder task) {

  public static TestShipsStoppedTaskBuilder stoppedOnShips(TaskStateBuilder task) {
    return new TestShipsStoppedTaskBuilder(task);
  }

  public TaskState build() {
    return task.work(wb ->
            wb.stop(
                new TaskStop(
                    TaskStop.Trigger.SHIPS,
                    1_700_000_000_000L,
                    "a ship asked past 3 without a new note")))
        .build();
  }
}
