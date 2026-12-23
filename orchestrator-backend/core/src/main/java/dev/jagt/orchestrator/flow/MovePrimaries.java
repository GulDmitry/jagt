package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import org.jspecify.annotations.Nullable;

final class MovePrimaries {

  private static final Map<TaskStatus, TaskAction> REQUEST_PRIMARIES =
      Map.of(
          TaskStatus.CI_POLLING, TaskAction.SWEEP,
          TaskStatus.CI_FAILED, TaskAction.SWEEP,
          TaskStatus.REVERTED, TaskAction.SHIP);

  private static final Map<TaskStatus, TaskAction> FIXED_PRIMARIES =
      Map.of(
          TaskStatus.NEW, TaskAction.FOCUS,
          TaskStatus.PLAN_PENDING, TaskAction.FOCUS,
          TaskStatus.IN_PROGRESS, TaskAction.FOCUS,
          TaskStatus.VERIFYING, TaskAction.FOCUS,
          TaskStatus.SHIPPING, TaskAction.FOCUS,
          TaskStatus.DEPLOY_CONFLICT, TaskAction.DEPLOY,
          TaskStatus.DEPLOYED, TaskAction.DONE);

  private MovePrimaries() {}

  static @Nullable TaskAction revertLeads(
      TaskStatus status, Facts facts, @Nullable TaskAction primary) {
    return status == TaskStatus.DEPLOY_CONFLICT
            && facts.delivery().revertConflict()
            && primary == TaskAction.DEPLOY
        ? TaskAction.REVERT
        : primary;
  }

  static @Nullable TaskAction primaryOf(
      TaskStatus status,
      boolean hasReviewRequest,
      RoundState round,
      boolean polled,
      boolean checksPending) {
    // The answer is what unblocks the session, whatever state-changing verb the status would
    // advise.
    if (Move.asking(status, round)) {
      return TaskAction.FOCUS;
    }
    if (Move.arbiterReading(status, round)) {
      return null;
    }
    return primaryOf(
        status, hasReviewRequest, round.report(), round.draftedReplies(), polled, checksPending);
  }

  static @Nullable TaskAction primaryOf(
      TaskStatus status,
      boolean hasReviewRequest,
      AgentReport report,
      boolean draftedReplies,
      boolean polled,
      boolean checksPending) {
    return switch (status) {
      case REVIEW_PENDING -> reviewPendingPrimary(hasReviewRequest, report, draftedReplies, polled);
      case CI_POLLING, CI_FAILED, REVERTED ->
          hasReviewRequest ? REQUEST_PRIMARIES.get(status) : TaskAction.FOCUS;
      case REVIEWED -> reviewedPrimary(hasReviewRequest, polled);
      case APPROVED -> approvedPrimary(hasReviewRequest, checksPending);
      case NEW, PLAN_PENDING, IN_PROGRESS, VERIFYING, SHIPPING, DEPLOY_CONFLICT, DEPLOYED ->
          FIXED_PRIMARIES.get(status);
      case DONE -> null;
    };
  }

  // yet.
  private static @Nullable TaskAction reviewPendingPrimary(
      boolean hasReviewRequest, AgentReport report, boolean draftedReplies, boolean polled) {
    return switch (report) {
      // Nothing polling means nothing will read the threads this round waits on, so the read is the
      // move.
      case NO_CHANGES ->
          hasReviewRequest
              ? draftedReplies ? TaskAction.SHIP : polled ? null : TaskAction.SWEEP
              : TaskAction.DONE;
      // A question never reaches here: it is answered above, from whatever status it was asked.
      case QUESTION, PERMISSION, PLAIN, WAIT -> TaskAction.SHIP;
    };
  }

  private static TaskAction approvedPrimary(boolean hasReviewRequest, boolean checksPending) {
    if (!hasReviewRequest) {
      return TaskAction.DONE;
    }
    return checksPending ? TaskAction.SWEEP : TaskAction.DEPLOY;
  }

  // approved.
  private static @Nullable TaskAction reviewedPrimary(boolean hasReviewRequest, boolean polled) {
    if (!hasReviewRequest) {
      return TaskAction.DONE;
    }
    return polled ? null : TaskAction.SWEEP;
  }
}
