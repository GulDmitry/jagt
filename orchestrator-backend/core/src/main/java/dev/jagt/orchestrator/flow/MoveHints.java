package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

final class MoveHints {

  private static final Map<TaskStatus, String> FIXED_HINTS =
      Map.of(
          TaskStatus.NEW, "agent is working; no action required",
          TaskStatus.IN_PROGRESS, "agent is working; no action required",
          TaskStatus.VERIFYING, "jagt is running this project's checks",
          TaskStatus.PLAN_PENDING, "a plan is waiting in `plan.md`; read it, then approve it",
          TaskStatus.SHIPPING, "agent is committing and pushing; wait",
          TaskStatus.DEPLOYED, "done closes the task; ship again to deploy further changes",
          TaskStatus.DONE, "closed");

  private MoveHints() {}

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
    return switch (status) {
      case REVIEW_PENDING -> ReviewHints.reviewPendingHint(hasReviewRequest, round, polled);
      case CI_POLLING -> ReviewHints.ciPollingHint(hasReviewRequest, polled);
      case CI_FAILED -> ReviewHints.ciFailedHint(hasReviewRequest);
      case REVIEWED ->
          ReviewHints.reviewedHint(hasReviewRequest, polled, facts.reach().requireApproval());
      case APPROVED -> approvedHint(facts);
      case DEPLOY_CONFLICT -> ReviewHints.deployConflictHint(facts);
      case REVERTED -> ReviewHints.revertedHint(hasReviewRequest);
      case NEW, IN_PROGRESS, VERIFYING, PLAN_PENDING, SHIPPING, DEPLOYED, DONE ->
          Objects.requireNonNull(FIXED_HINTS.get(status));
    };
  }
}
