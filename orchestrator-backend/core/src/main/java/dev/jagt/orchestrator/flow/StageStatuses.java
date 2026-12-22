package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.task.TaskStatus.DONE;
import static dev.jagt.orchestrator.task.TaskStatus.IN_PROGRESS;
import static dev.jagt.orchestrator.task.TaskStatus.NEW;
import static dev.jagt.orchestrator.task.TaskStatus.SHIPPING;
import static dev.jagt.orchestrator.task.TaskStatus.VERIFYING;

import dev.jagt.orchestrator.task.TaskStatus;
import java.util.EnumSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** The predicates naming one stage of a task's way to review. */
public final class StageStatuses {

  private static final Set<TaskStatus> WATCHED = EnumSet.of(NEW, IN_PROGRESS, SHIPPING);

  private StageStatuses() {}

  /**
   * Where the agent is expected to act, so its silence means death; NEW for one that died before
   * reporting.
   */
  public static boolean watched(TaskStatus status) {
    return WATCHED.contains(status);
  }

  /** Whether the task is closed for good. */
  public static boolean finished(TaskStatus status) {
    return status == DONE;
  }

  /** Whether the agent has handed the change over and the review is the next step. */
  public static boolean awaitsReview(TaskStatus status) {
    return status.awaitsReview();
  }

  /** Whether the agent is working on the change; false for a status none names. */
  public static boolean inProgress(@Nullable TaskStatus status) {
    return status != null && status.inProgress();
  }

  /** Whether the agent is shipping the change. */
  public static boolean shipping(TaskStatus status) {
    return status.shipping();
  }

  /**
   * A hand-back jagt holds until it has run the project's verification command; its agent's silence
   * is no stall.
   */
  public static boolean awaitingVerification(TaskStatus status) {
    return status == VERIFYING;
  }

  /** Live on the deploy branch, so its session checks the change where it landed. */
  public static boolean checkedWhereItLanded(TaskStatus status) {
    return status.checkedWhereItLanded();
  }

  /** Handed back as a deploy conflict, which a pipeline read on the deploy branch may still end. */
  public static boolean deployConflicted(TaskStatus status) {
    return status.deployConflicted();
  }

  /** Out for review; false for a status none names. */
  public static boolean pollingCi(@Nullable TaskStatus status) {
    return status != null && status.pollingCi();
  }

  /** A plan waiting to be read, rather than a round of code; false for a status none names. */
  public static boolean holdsPlan(@Nullable TaskStatus status) {
    return status != null && status.holdsPlan();
  }
}
