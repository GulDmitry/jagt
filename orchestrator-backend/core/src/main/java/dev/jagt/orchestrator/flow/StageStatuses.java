package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.task.TaskStatus.DEPLOYED;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOY_CONFLICT;
import static dev.jagt.orchestrator.task.TaskStatus.DONE;
import static dev.jagt.orchestrator.task.TaskStatus.IN_PROGRESS;
import static dev.jagt.orchestrator.task.TaskStatus.NEW;
import static dev.jagt.orchestrator.task.TaskStatus.PLAN_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEW_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.SHIPPING;
import static dev.jagt.orchestrator.task.TaskStatus.VERIFYING;

import dev.jagt.orchestrator.task.TaskStatus;
import java.util.EnumSet;
import java.util.Set;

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
    return status == REVIEW_PENDING;
  }

  /** Whether the agent is working on the change. */
  public static boolean inProgress(TaskStatus status) {
    return status == IN_PROGRESS;
  }

  /** Whether the agent is shipping the change. */
  public static boolean shipping(TaskStatus status) {
    return status == SHIPPING;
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
    return status == DEPLOYED;
  }

  /** Handed back as a deploy conflict, which a pipeline read on the deploy branch may still end. */
  public static boolean deployConflicted(TaskStatus status) {
    return status == DEPLOY_CONFLICT;
  }

  /** A plan waiting to be read, rather than a round of code. */
  public static boolean holdsPlan(TaskStatus status) {
    return status == PLAN_PENDING;
  }
}
