package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.view.RoundState;

final class ReviewHints {

  private ReviewHints() {}

  static String ciFailedHint(boolean hasReviewRequest) {
    return hasReviewRequest
        ? "sweep relays the failure to the agent"
        : "no review request to read the failure from; see the Session tab";
  }

  static String deployConflictHint(Facts facts) {
    return facts.delivery().revertConflict()
        ? "resolve the conflict in the revert worktree, git add, then revert"
        : "resolve the conflict in the deploy worktree, git add, then deploy";
  }

  static String revertedHint(boolean hasReviewRequest) {
    return hasReviewRequest
        ? "the deploy was reverted: ship a fix, or done to close"
        : "the deploy was reverted and no request is open; see the Session tab";
  }

  static String reviewPendingHint(boolean hasReviewRequest, RoundState round, boolean polled) {
    return switch (round.report()) {
      case NO_CHANGES -> noChangesHint(hasReviewRequest, round.draftedReplies(), polled);
      case QUESTION, PERMISSION, PLAIN, WAIT -> "read the diff in the Diff tab, then ship";
    };
  }

  private static String noChangesHint(
      boolean hasReviewRequest, boolean draftedReplies, boolean polled) {
    if (!hasReviewRequest) {
      return "no code changed this round; ship opens the review request";
    }
    if (draftedReplies) {
      return "no code changed; ship posts the drafted replies and nothing else";
    }
    return polled ? "nothing to ship; the open threads are the reviewer's move" : notPollingHint();
  }

  // advised.
  static String ciPollingHint(boolean hasReviewRequest, boolean polled) {
    if (!hasReviewRequest) {
      return "no review request on this task; see the Session tab";
    }
    return polled ? "waiting for comments and checks; sweep reads them now" : notPollingHint();
  }

  // alone.
  static String reviewedHint(boolean hasReviewRequest, boolean polled, boolean requireApproval) {
    if (!hasReviewRequest) {
      return "nothing to approve: no request on this task; see the Session tab, or done to close";
    }
    if (requireApproval) {
      return "nothing unresolved: deploy waits for the host's approval"
          + " (deploy.requireApproval is on)";
    }
    return polled
        ? "nothing unresolved: waiting for an approval — deploy without one, or done"
        : "nothing is polling for the approval; sweep reads it now";
  }

  private static String notPollingHint() {
    return "nothing is polling this round; sweep reads the comments and checks now";
  }
}
