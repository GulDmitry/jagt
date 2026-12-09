package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.util.List;

/**
 * The host read's beat stands only while reads running cannot list the checks: its deadline counts
 * from the first of them on the round's requests, a listed read ends it, a lift counts it afresh,
 * and a lost reach of jagt's own holds it.
 */
final class HostReadBeat {

  private static final String STEP = new ProgressStep.HostRead().id();

  private HostReadBeat() {}

  static TaskState unread(TaskState task, long at) {
    String round = Generation.of(Generation.Kind.ROUND, task).at();
    StepBeat last = task.standing().beats().get(STEP);
    return last != null && last.generation().equals(round)
        ? task
        : task.withStanding(s -> s.withBeat(STEP, new StepBeat(at, at, 0, 0, round)));
  }

  static TaskState listed(TaskState task) {
    return task.withStanding(s -> s.withoutBeat(STEP));
  }

  static TaskState held(TaskState task, long now) {
    StepBeat last = task.standing().beats().get(STEP);
    return last == null
        ? task
        : task.withStanding(s ->
            s.withBeat(
                STEP,
                new StepBeat(last.since(), now, last.attempts(), last.reds(), last.generation())));
  }

  static TaskState stamped(TaskState after, List<TaskEffect> effects, long now) {
    StepBeat last = after.standing().beats().get(STEP);
    return last == null || effects.stream().noneMatch(TaskEffect.Lifts.class::isInstance)
        ? after
        : after.withStanding(
            s -> s.withBeat(STEP, new StepBeat(now, now, 0, 0, last.generation())));
  }
}
