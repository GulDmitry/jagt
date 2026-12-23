package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import org.jspecify.annotations.Nullable;

final class MoveOwners {

  private static final String SESSION_TAB = "open the Session tab";

  private static final Map<TaskStatus, String> REQUEST_ACTS =
      Map.of(
          TaskStatus.CI_POLLING, "read the review",
          TaskStatus.CI_FAILED, "relay the failed checks",
          TaskStatus.REVERTED, "ship a fix");

  private static final Map<TaskStatus, String> FIXED_ACTS =
      Map.of(
          TaskStatus.DEPLOY_CONFLICT, "resolve the conflict",
          TaskStatus.PLAN_PENDING, "read the plan");

  private MoveOwners() {}

  /** An agent that stopped is not working, whatever status it kept: the wait is the human's. */
  static Owner ownerOf(
      TaskStatus status,
      boolean hasReviewRequest,
      RoundState round,
      boolean agentSilent,
      boolean pollStopped,
      Facts facts) {
    if (Move.arbiterReading(status, round) || Checkers.reading(round.checkers()).isPresent()) {
      return Owner.AGENT;
    }
    // ASKING IS STOPPING, whatever status it was asked from: the session waits until its question
    // is answered.
    if (Move.asking(status, round)) {
      return turnOf(status, round, facts);
    }
    Owner owner = waitingOn(status, hasReviewRequest, round, facts);
    if (owner == Owner.AGENT && agentSilent && !StageStatuses.awaitingVerification(status)) {
      return Owner.YOU;
    }
    // A wait on the code host that nothing will look at again is a wait on the HUMAN.
    return owner == Owner.CI && pollStopped ? Owner.YOU : owner;
  }

  /** Whose turn a status ALONE means. */
  static Owner ownerOf(TaskStatus status) {
    return turnOf(status, RoundState.NONE, Facts.defaults());
  }

  static Attention attentionOf(Owner owner, TaskStatus status, RoundState round, boolean polled) {
    if (owner != Owner.YOU) {
      return Attention.NONE;
    }
    if (Move.asking(status, round)) {
      return polled && status == TaskStatus.REVIEW_PENDING
          ? Attention.OPTIONAL
          : Attention.REQUIRED;
    }
    return status == TaskStatus.APPROVED || status == TaskStatus.REVERTED
        ? Attention.OPTIONAL
        : Attention.REQUIRED;
  }

  /**
   * WHICH act is wanted, in the words a chip has room for; null exactly when {@link Attention} is
   * {@code NONE}. The quiet tier says so in grammar rather than in colour: an imperative
   * interrupts, an offer does not.
   */
  static @Nullable String ask(
      TaskStatus status,
      boolean hasReviewRequest,
      RoundState round,
      boolean agentSilent,
      Attention attention,
      boolean checksPending) {
    if (attention == Attention.NONE) {
      return null;
    }
    String act = act(status, hasReviewRequest, round, agentSilent, checksPending);
    return attention == Attention.OPTIONAL ? "you can " + act : act;
  }

  static @Nullable String act(
      TaskStatus status,
      boolean hasReviewRequest,
      RoundState round,
      boolean agentSilent,
      boolean checksPending) {
    if (Move.asking(status, round)) {
      // A round already back is READ, not answered: the session that asked it has finished the
      // round.
      return status == TaskStatus.REVIEW_PENDING ? "review the round" : "answer the session";
    }
    if (ownerOf(status) == Owner.AGENT && agentSilent) {
      return "check the stopped session";
    }
    return actOf(status, hasReviewRequest, round, checksPending);
  }

  private static @Nullable String actOf(
      TaskStatus status, boolean hasReviewRequest, RoundState round, boolean checksPending) {
    return switch (status) {
      case REVIEW_PENDING -> reviewPendingAct(hasReviewRequest, round);
      case CI_POLLING, CI_FAILED, REVERTED ->
          hasReviewRequest ? REQUEST_ACTS.get(status) : SESSION_TAB;
      case REVIEWED -> hasReviewRequest ? "check for the approval" : "close the task";
      case APPROVED -> approvedAct(hasReviewRequest, checksPending);
      case DEPLOY_CONFLICT, PLAN_PENDING -> FIXED_ACTS.get(status);
      case NEW, IN_PROGRESS, VERIFYING, SHIPPING, DEPLOYED, DONE -> null;
    };
  }

  private static String approvedAct(boolean hasReviewRequest, boolean checksPending) {
    if (!hasReviewRequest) {
      return "close the task";
    }
    return checksPending ? "read the checks" : "deploy it";
  }

  private static String reviewPendingAct(boolean hasReviewRequest, RoundState round) {
    return switch (round.report()) {
      case NO_CHANGES ->
          hasReviewRequest
              ? round.draftedReplies() ? "post the drafted replies" : "read the review"
              : "close the task";
      case QUESTION, PERMISSION, PLAIN, WAIT -> "review and ship";
    };
  }

  /** Whose turn it is before liveness and the poller are taken into account. */
  private static Owner waitingOn(
      TaskStatus status, boolean hasReviewRequest, RoundState round, Facts facts) {
    // The only move left hands the same threads back, so the wait belongs to whoever writes the
    // next comment.
    if (status == TaskStatus.REVIEW_PENDING
        && hasReviewRequest
        && round.report() == AgentReport.NO_CHANGES
        && !round.draftedReplies()) {
      return Owner.CI;
    }
    // Out with the reviewers, with nothing for them to review: nobody but a human can move that.
    if (HandOverStatuses.outForReview(status) && !hasReviewRequest) {
      return Owner.YOU;
    }
    if (status == TaskStatus.REVIEW_PENDING && round.report() == AgentReport.NO_CHANGES) {
      return Owner.YOU;
    }
    return turnOf(status, round, facts);
  }

  static Owner turnOf(TaskStatus status, RoundState round, Facts facts) {
    return Owner.of(
        Turns.next(
            status, round.report(), StopHold.NONE, round.checkers(), round.arbiter(), facts));
  }
}
