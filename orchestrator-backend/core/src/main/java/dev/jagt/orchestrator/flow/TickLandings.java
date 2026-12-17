package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;

/** Where a tick's effects land a task, read off the effects alone. */
final class TickLandings {

  private TickLandings() {}

  static TaskMove.Ticked withUnshipped(TaskMove.Ticked tick) {
    return new TaskMove.Ticked(
        tick.greenOnHead(),
        tick.redOnHead(),
        tick.resolved(),
        tick.redOnDeploy(),
        true,
        tick.liveDeploy());
  }

  static boolean landsOnTheRequest(List<TaskEffect> effects, TaskState task) {
    TaskStatus to = landedOn(effects, task);
    return to != task.standing().status()
        && (to == TaskStatus.REVIEWED || to == TaskStatus.APPROVED);
  }

  static TaskStatus landedOn(List<TaskEffect> effects, TaskState task) {
    return effects.stream()
        .filter(TaskEffect.Lands.class::isInstance)
        .map(effect -> ((TaskEffect.Lands) effect).to())
        .reduce((_, last) -> last)
        .orElse(task.standing().status());
  }
}
