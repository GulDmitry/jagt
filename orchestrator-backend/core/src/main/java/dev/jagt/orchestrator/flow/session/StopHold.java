package dev.jagt.orchestrator.flow.session;

import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.stop.TaskStop;

/**
 * Whose a standing stop is to lift: nobody's where none stands, the Master's until it was asked or
 * its bound is spent, else the human's.
 */
public enum StopHold {
  NONE,
  HUMAN,
  ARBITER;

  /** Stops the Master lifts between two lifts of the human's. */
  public static final int LIFTS_PER_HUMAN = 1;

  public static StopHold of(TaskState task, Arbiter.Profile profile) {
    TaskStop stop = task.work().stop();
    if (stop == null) {
      return NONE;
    }
    return mayBeLifted(task) && profile.may(MasterRight.LIFT) && !asked(task) ? ARBITER : HUMAN;
  }

  /** A stop of a trigger the Master decides, while its bound is unspent. */
  public static boolean mayBeLifted(TaskState task) {
    TaskStop stop = task.work().stop();
    return stop != null
        && StandInStatuses.liftedByTheArbiter(stop.trigger())
        && task.work().arbiterOrNone().liftedStops() < LIFTS_PER_HUMAN;
  }

  /** The Master was asked about the stop standing, so it is not asked again. */
  public static boolean asked(TaskState task) {
    TaskStop stop = task.work().stop();
    return stop != null && task.work().arbiterOrNone().askedStop().equals(stop.key());
  }
}
