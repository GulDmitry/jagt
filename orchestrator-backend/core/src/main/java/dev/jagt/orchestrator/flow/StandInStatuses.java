package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.task.TaskStatus.PLAN_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEW_PENDING;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.EnumSet;
import java.util.Set;

/** The predicates naming what the Master reads or decides where it stands in for the human. */
public final class StandInStatuses {

  private static final Set<TaskStatus> READ_BY_ARBITER = EnumSet.of(PLAN_PENDING, REVIEW_PENDING);

  private static final Set<TaskStop.Trigger> ARBITER_LIFTED =
      EnumSet.of(
          TaskStop.Trigger.STALLED,
          TaskStop.Trigger.SHIPS,
          TaskStop.Trigger.ROUNDS,
          TaskStop.Trigger.PACE,
          TaskStop.Trigger.SILENT,
          TaskStop.Trigger.UNCHANGED_FAILURE);

  private StandInStatuses() {}

  /** A plan or a round handed back, which the Master reads before the human where it runs. */
  public static boolean readByTheArbiter(TaskStatus status) {
    return READ_BY_ARBITER.contains(status);
  }

  /** A hand-back the Master reads next, once verification has passed where one runs. */
  public static boolean headedForTheArbiter(TaskStatus status) {
    return StageStatuses.awaitingVerification(status) || readByTheArbiter(status);
  }

  /**
   * A request green with every thread closed, which in act the Master deploys as the human would;
   * {@code requireApproval} leaves one read but not yet approved alone.
   */
  public static boolean deployedByTheArbiter(TaskStatus status, boolean requireApproval) {
    return HandOverStatuses.awaitsApproval(status)
        && !(requireApproval && StatusSets.reviewed(status));
  }

  /**
   * A stop of this trigger is a loop jagt suspected, which in act the Master decides; the others
   * are the human's or end on a read.
   */
  public static boolean liftedByTheArbiter(TaskStop.Trigger trigger) {
    return ARBITER_LIFTED.contains(trigger);
  }
}
