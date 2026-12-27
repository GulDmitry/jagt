package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;

/** The moves of what a task's points still owe their channels. */
public final class DeliveryMoves {

  private final Reduction engine;

  DeliveryMoves(Reduction engine) {
    this.engine = engine;
  }

  public TaskState due(TaskState task, String pointId, String channel, String key, long since) {
    return engine.step(task, new Bookkeeping.DeliveryDue(pointId, channel, key, since));
  }

  public TaskState settled(TaskState task, String pointId, String channel, String key) {
    return engine.step(task, new Bookkeeping.DeliverySettled(pointId, channel, key));
  }
}
