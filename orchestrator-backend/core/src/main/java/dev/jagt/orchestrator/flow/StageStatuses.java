package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.task.TaskStatus.DONE;
import static dev.jagt.orchestrator.task.TaskStatus.IN_PROGRESS;
import static dev.jagt.orchestrator.task.TaskStatus.NEW;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEW_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.SHIPPING;

import dev.jagt.orchestrator.task.TaskStatus;
import java.util.EnumSet;
import java.util.Set;

/** The predicates naming one stage of a task's way to review. */
final class StageStatuses {

  private static final Set<TaskStatus> WATCHED = EnumSet.of(NEW, IN_PROGRESS, SHIPPING);

  private StageStatuses() {}

  static boolean watched(TaskStatus status) {
    return WATCHED.contains(status);
  }

  static boolean finished(TaskStatus status) {
    return status == DONE;
  }

  static boolean awaitsReview(TaskStatus status) {
    return status == REVIEW_PENDING;
  }

  static boolean inProgress(TaskStatus status) {
    return status == IN_PROGRESS;
  }

  static boolean shipping(TaskStatus status) {
    return status == SHIPPING;
  }
}
