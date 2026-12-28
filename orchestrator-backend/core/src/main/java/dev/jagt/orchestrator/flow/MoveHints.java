package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.ClosedTable;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Map;
import org.jspecify.annotations.Nullable;

final class MoveHints {

  private static final StatusHint WORKING = fixed("agent is working; no action required");

  private static final Map<TaskStatus, StatusHint> HINTS =
      ClosedTable.over(
          TaskStatus.class,
          Map.ofEntries(
              Map.entry(TaskStatus.NEW, WORKING),
              Map.entry(TaskStatus.IN_PROGRESS, WORKING),
              Map.entry(TaskStatus.VERIFYING, fixed("jagt is running this project's checks")),
              Map.entry(
                  TaskStatus.PLAN_PENDING,
                  fixed("a plan is waiting in `plan.md`; read it, then approve it")),
              Map.entry(TaskStatus.SHIPPING, fixed("agent is committing and pushing; wait")),
              Map.entry(
                  TaskStatus.DEPLOYED,
                  fixed("done closes the task; ship again to deploy further changes")),
              Map.entry(TaskStatus.DONE, fixed("closed")),
              Map.entry(
                  TaskStatus.REVIEW_PENDING,
                  (hasReviewRequest, round, polled, _) ->
                      ReviewHints.reviewPendingHint(hasReviewRequest, round, polled)),
              Map.entry(
                  TaskStatus.CI_POLLING,
                  (hasReviewRequest, _, polled, _) ->
                      ReviewHints.ciPollingHint(hasReviewRequest, polled)),
              Map.entry(
                  TaskStatus.CI_FAILED,
                  (hasReviewRequest, _, _, _) -> ReviewHints.ciFailedHint(hasReviewRequest)),
              Map.entry(
                  TaskStatus.REVIEWED,
                  (hasReviewRequest, _, polled, facts) ->
                      ReviewHints.reviewedHint(
                          hasReviewRequest, polled, facts.reach().requireApproval())),
              Map.entry(TaskStatus.APPROVED, (_, _, _, facts) -> approvedHint(facts)),
              Map.entry(
                  TaskStatus.DEPLOY_CONFLICT,
                  (_, _, _, facts) -> ReviewHints.deployConflictHint(facts)),
              Map.entry(
                  TaskStatus.REVERTED,
                  (hasReviewRequest, _, _, _) -> ReviewHints.revertedHint(hasReviewRequest))));

  private MoveHints() {}

  private static StatusHint fixed(String hint) {
    return (_, _, _, _) -> hint;
  }

  private static String approvedHint(Facts facts) {
    return facts.delivery().checksPending()
        ? "approved: deploy waits for the checks to read green on the head"
        : "approved: deploy or done";
  }

  private static String askingHint(TaskStatus status, RoundState round) {
    if (MoveOwners.turnOf(status, round, Facts.defaults()) == Owner.AGENT) {
      return "the Master is answering the session; no action required";
    }
    // At REVIEW_PENDING the round is already back, so the answer is followed by a ship.
    return status == TaskStatus.REVIEW_PENDING
        ? "read the round and the question it left in the Session tab, then ship"
        : "answer the question in the Session tab";
  }

  /** One line of prose, for a hint line or a button tooltip. */
  static String hint(
      TaskStatus status,
      boolean hasReviewRequest,
      RoundState round,
      boolean agentSilent,
      boolean polled,
      Facts facts) {
    String early = earlyHint(status, round, agentSilent);
    if (early != null) {
      return early;
    }
    return statusHint(status, hasReviewRequest, round, polled, facts);
  }

  private static @Nullable String earlyHint(
      TaskStatus status, RoundState round, boolean agentSilent) {
    if (Move.arbiterReading(status, round)) {
      return "the Master is reading this round; no action required";
    }
    if (Move.asking(status, round)) {
      return askingHint(status, round);
    }
    if (MoveOwners.ownerOf(status) == Owner.AGENT && agentSilent) {
      return "agent stopped without reporting: see why in the Session tab, or respawn";
    }
    return null;
  }

  private static String statusHint(
      TaskStatus status, boolean hasReviewRequest, RoundState round, boolean polled, Facts facts) {
    return ClosedTable.row(HINTS, status).of(hasReviewRequest, round, polled, facts);
  }

  @FunctionalInterface
  private interface StatusHint {

    String of(boolean hasReviewRequest, RoundState round, boolean polled, Facts facts);
  }
}
