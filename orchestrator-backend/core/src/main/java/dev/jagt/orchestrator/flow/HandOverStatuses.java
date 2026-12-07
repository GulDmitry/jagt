package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.task.TaskStatus.CI_FAILED;
import static dev.jagt.orchestrator.task.TaskStatus.CI_POLLING;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOYED;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOY_CONFLICT;
import static dev.jagt.orchestrator.task.TaskStatus.PLAN_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEWED;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEW_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.SHIPPING;

import dev.jagt.orchestrator.task.TaskStatus;
import java.util.EnumSet;
import java.util.Set;

/** The predicates naming who holds a task once its agent handed it over. */
final class HandOverStatuses {

  private static final Set<TaskStatus> READ_BY_ARBITER = EnumSet.of(PLAN_PENDING, REVIEW_PENDING);

  private static final Set<TaskStatus> OUT_FOR_REVIEW = EnumSet.of(CI_POLLING, REVIEWED);

  private static final Set<TaskStatus> HANDED_BACK = EnumSet.of(REVIEW_PENDING, CI_FAILED);

  private static final Set<TaskStatus> AWAITING_ORDER = EnumSet.of(SHIPPING, DEPLOY_CONFLICT);

  private static final Set<TaskStatus> HANDED_OVER =
      StatusSets.union(StatusSets.WAITING_DEPLOY, DEPLOYED);

  private HandOverStatuses() {}

  static boolean readByTheArbiter(TaskStatus status) {
    return READ_BY_ARBITER.contains(status);
  }

  static boolean outForReview(TaskStatus status) {
    return OUT_FOR_REVIEW.contains(status);
  }

  static boolean handedBack(TaskStatus status) {
    return HANDED_BACK.contains(status);
  }

  static boolean awaitsItsInstruction(TaskStatus status) {
    return AWAITING_ORDER.contains(status);
  }

  static boolean waitsForDeploy(TaskStatus status) {
    return StatusSets.WAITING_DEPLOY.contains(status);
  }

  static boolean waitsOnTheHost(TaskStatus status) {
    return StatusSets.WAITING_ON_HOST.contains(status);
  }

  static boolean handedOver(TaskStatus status) {
    return HANDED_OVER.contains(status);
  }
}
