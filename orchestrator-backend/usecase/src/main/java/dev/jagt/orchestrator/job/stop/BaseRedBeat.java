package dev.jagt.orchestrator.job.stop;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.StepBeat;

/**
 * The last run of the verify command for a stop on a red base, stored under an id no step has, so a
 * restart keeps the beat.
 */
final class BaseRedBeat {

  private static final String ID = "BASE_RED_RECHECK";

  private BaseRedBeat() {}

  static TaskState ran(TaskState task, long now) {
    return task.withStanding(standing -> standing.withBeat(ID, new StepBeat(now, now, 0, 0, "")));
  }

  static long lastRun(TaskState task) {
    StepBeat beat = task.standing().beats().get(ID);
    return beat == null ? 0 : beat.lastAt();
  }
}
