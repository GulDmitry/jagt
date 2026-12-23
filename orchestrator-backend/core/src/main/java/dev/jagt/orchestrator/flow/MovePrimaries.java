package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.ClosedTable;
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

  private static final StatusPrimary FOCUS = fixed(TaskAction.FOCUS);

  private static final Map<TaskStatus, StatusPrimary> PRIMARIES =
      ClosedTable.over(
          TaskStatus.class,
          Map.ofEntries(
              Map.entry(
                  TaskStatus.REVIEW_PENDING,
                  (hasReviewRequest, report, draftedReplies, polled, _) ->
                      reviewPendingPrimary(hasReviewRequest, report, draftedReplies, polled)),
              Map.entry(TaskStatus.CI_POLLING, requestPrimary(TaskStatus.CI_POLLING)),
              Map.entry(TaskStatus.CI_FAILED, requestPrimary(TaskStatus.CI_FAILED)),
              Map.entry(TaskStatus.REVERTED, requestPrimary(TaskStatus.REVERTED)),
              Map.entry(
                  TaskStatus.REVIEWED,
                  (hasReviewRequest, _, _, polled, _) -> reviewedPrimary(hasReviewRequest, polled)),
              Map.entry(
                  TaskStatus.APPROVED,
                  (hasReviewRequest, _, _, _, checksPending) ->
                      approvedPrimary(hasReviewRequest, checksPending)),
              Map.entry(TaskStatus.NEW, FOCUS),
              Map.entry(TaskStatus.PLAN_PENDING, FOCUS),
              Map.entry(TaskStatus.IN_PROGRESS, FOCUS),
              Map.entry(TaskStatus.VERIFYING, FOCUS),
              Map.entry(TaskStatus.SHIPPING, FOCUS),
              Map.entry(TaskStatus.DEPLOY_CONFLICT, fixed(TaskAction.DEPLOY)),
              Map.entry(TaskStatus.DEPLOYED, fixed(TaskAction.DONE)),
              Map.entry(TaskStatus.DONE, fixed(null))));

  private MovePrimaries() {}

  private static StatusPrimary fixed(@Nullable TaskAction primary) {
    return (_, _, _, _, _) -> primary;
  }

  private static StatusPrimary requestPrimary(TaskStatus status) {
    return (hasReviewRequest, _, _, _, _) ->
        hasReviewRequest ? REQUEST_PRIMARIES.get(status) : TaskAction.FOCUS;
  }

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
    return ClosedTable.row(PRIMARIES, status)
        .of(hasReviewRequest, report, draftedReplies, polled, checksPending);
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

  @FunctionalInterface
  private interface StatusPrimary {

    @Nullable TaskAction of(
        boolean hasReviewRequest,
        AgentReport report,
        boolean draftedReplies,
        boolean polled,
        boolean checksPending);
  }
}
