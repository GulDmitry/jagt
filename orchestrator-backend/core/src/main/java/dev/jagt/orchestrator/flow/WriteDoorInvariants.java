package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskState;
import java.util.ArrayList;
import java.util.List;

/**
 * The invariants of the write that the chart's step can break and nothing below {@code flow/} can
 * bypass: S1, a status change is one fired edge; S5, a stopped task takes only the read its stop
 * names.
 */
final class WriteDoorInvariants {

  private static final long ONE_FIRED_EDGE = 1;

  private WriteDoorInvariants() {}

  static List<InvariantBreak> broken(TaskState task, TaskMove move, List<TaskEffect> effects) {
    long landings = effects.stream().filter(TaskEffect::landsStatus).count();
    List<InvariantBreak> broken = new ArrayList<>();
    if (landings > ONE_FIRED_EDGE) {
      broken.add(violation("S1", task, move, landings + " statuses land in one step"));
    }
    if (landings > 0 && move instanceof TaskMove.Ticked tick) {
      StopKind stop = StopKind.of(task.work().stop());
      if (stop != StopKind.NONE && !named(stop, tick)) {
        broken.add(violation("S5", task, move, "a tick lands a task stopped on " + stop));
      }
    }
    return broken;
  }

  private static boolean named(StopKind stop, TaskMove.Ticked tick) {
    return tick.redOnDeploy() ? stop == StopKind.DEPLOY_READ : stop == StopKind.HOST_READ;
  }

  private static InvariantBreak violation(
      String invariant, TaskState task, TaskMove move, String said) {
    return new InvariantBreak(
        invariant, move.getClass().getSimpleName(), task.ticket().alias(), said);
  }
}
