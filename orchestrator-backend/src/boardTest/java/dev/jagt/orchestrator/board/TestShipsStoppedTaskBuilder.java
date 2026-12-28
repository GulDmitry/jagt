package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;

public record TestShipsStoppedTaskBuilder(TaskStateBuilder task) {

  public static TestShipsStoppedTaskBuilder stoppedOnShips(TaskStateBuilder task) {
    return new TestShipsStoppedTaskBuilder(task);
  }

  public TaskState build() {
    return heldOn(stop());
  }

  public TaskState buildReadAs(StopTriage read) {
    return heldOn(stop().withRead(read));
  }

  private TaskState heldOn(TaskStop stop) {
    return task.work(wb -> wb.stop(stop).master(Master.defaults().withAskedStop(stop.key())))
        .build();
  }

  private static TaskStop stop() {
    return new TaskStop(
        TaskStop.Trigger.SHIPS, 1_700_000_000_000L, "a ship asked past 3 without a new note");
  }
}
