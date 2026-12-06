package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.Phase;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What a task IS to a human: whose turn it is, which phase it reads as, what to do next and in what
 * words. Total over {@link TaskStatus} × {@link AgentReport}, the report being an input because all
 * three outcomes of a review round end at the same status. WHICH actions are legal is {@link
 * FlowRules}. Liveness is projected as "not live" for the rules: probing per task per render would
 * cost a process spawn.
 */
public record Move(
    Phase phase,
    Owner owner,
    Attention attention,
    @Nullable String ask,
    List<TaskAction> actions,
    @Nullable TaskAction primary,
    String hint) {

  public static Move forTask(
      FlowRules rules, TaskStatus status, Facts facts, RoundState round, boolean agentSilent) {
    return forTask(rules, status, facts, round, agentSilent, AutoReviewWatch.none());
  }

  /**
   * The WATCH rather than a flag off it: a promised poll that STOPPED and no poller at all are
   * different cards.
   */
  public static Move forTask(
      FlowRules rules,
      TaskStatus status,
      Facts facts,
      RoundState round,
      boolean agentSilent,
      AutoReviewWatch watch) {
    if (facts.workspace().gitStateChanged()) {
      return new Move(
          phaseOf(status),
          Owner.YOU,
          Attention.REQUIRED,
          "read what git changed",
          rules.allowed(status, facts),
          TaskAction.TRUST,
          "git config or hooks changed since you trusted them; read the line, then trust");
    }
    if (facts.hold().stopped()
        && facts.hold().stopIsTheArbiters()
        && round.arbiter().may(MasterRight.LIFT)) {
      return arbiterDecidesStop(rules, status, facts);
    }
    if (facts.hold().paused()) {
      return new Move(
          phaseOf(status),
          Owner.YOU,
          Attention.OPTIONAL,
          "you can lift the pause",
          rules.allowed(status, facts),
          TaskAction.LIFT,
          "you paused this task; lift your pause to let jagt move it again");
    }
    if (facts.hold().stopped()) {
      return new Move(
          phaseOf(status),
          Owner.YOU,
          Attention.REQUIRED,
          "lift the stop",
          rules.allowed(status, facts),
          TaskAction.LIFT,
          "the task is stopped; hover for why and what to check, then lift or close");
    }
    if (facts.workspace().repoRequested() && asking(status, round)) {
      return new Move(
          phaseOf(status),
          Owner.YOU,
          Attention.REQUIRED,
          "add the repository",
          rules.allowed(status, facts),
          TaskAction.ADD_REPO,
          "the session asked for another repository: add it, or answer in the Session tab");
    }
    if (nothingLeftToLand(status, facts, round)) {
      return new Move(
          phaseOf(status),
          Owner.YOU,
          Attention.OPTIONAL,
          "you can close the task",
          rules.allowed(status, facts),
          TaskAction.DONE,
          "every request is merged: nothing is left to approve or deploy; done closes the task");
    }
    if (status == TaskStatus.REVIEW_PENDING
        && facts.delivery().shippedNoRequest()
        && !asking(status, round)) {
      return new Move(
          phaseOf(status),
          Owner.YOU,
          Attention.REQUIRED,
          "deploy it",
          rules.allowed(status, facts),
          TaskAction.DEPLOY,
          "shipped without a request, so no review is open: deploy it, or ship again after more"
              + " work");
    }
    boolean hasReviewRequest = facts.delivery().hasReviewRequest();
    boolean polled = watch.state() == AutoReviewWatch.State.WATCHING;
    Owner owner = ownerOf(status, hasReviewRequest, round, agentSilent, watch.stopped(), facts);
    Attention attention = attentionOf(owner, status, round, polled);
    return new Move(
        phaseOf(status),
        owner,
        attention,
        ask(
            status,
            hasReviewRequest,
            round,
            agentSilent,
            attention,
            facts.delivery().checksPending()),
        rules.allowed(status, facts),
        revertLeads(
            status,
            facts,
            primaryOf(status, hasReviewRequest, round, polled, facts.delivery().checksPending())),
        hint(status, hasReviewRequest, round, agentSilent, polled, facts));
  }

  private static Move arbiterDecidesStop(FlowRules rules, TaskStatus status, Facts facts) {
    return new Move(
        phaseOf(status),
        Owner.AGENT,
        Attention.NONE,
        null,
        rules.allowed(status, facts),
        null,
        "the Master is deciding this stop; no action required");
  }

  private static @Nullable TaskAction revertLeads(
      TaskStatus status, Facts facts, @Nullable TaskAction primary) {
    return status == TaskStatus.DEPLOY_CONFLICT
            && facts.delivery().revertConflict()
            && primary == TaskAction.DEPLOY
        ? TaskAction.REVERT
        : primary;
  }

  /**
   * Merged requests leave the approval and the deploy nothing to act on, so only the close is left.
   */
  private static boolean nothingLeftToLand(TaskStatus status, Facts facts, RoundState round) {
    return facts.delivery().requestMerged()
        && awaitsApprovalOrClose(status)
        && !asking(status, round)
        && !arbiterReading(status, round);
  }

  private static boolean awaitsApprovalOrClose(TaskStatus status) {
    return FlowRules.awaitsApproval(status)
        || status == TaskStatus.REVIEW_PENDING
        || status == TaskStatus.REVERTED;
  }

  private static Phase phaseOf(TaskStatus status) {
    return switch (status) {
      case NEW, PLAN_PENDING, IN_PROGRESS -> Phase.BUILD;
      case REVIEW_PENDING -> Phase.REVIEW;
      case VERIFYING, SHIPPING, CI_POLLING, CI_FAILED -> Phase.CHECK;
      case REVIEWED, APPROVED -> Phase.READY;
      case DEPLOYED, DEPLOY_CONFLICT, REVERTED -> Phase.DEPLOY;
      case DONE -> Phase.DONE;
    };
  }

  /** An agent that stopped is not working, whatever status it kept: the wait is the human's. */
  private static Owner ownerOf(
      TaskStatus status,
      boolean hasReviewRequest,
      RoundState round,
      boolean agentSilent,
      boolean pollStopped,
      Facts facts) {
    if (arbiterReading(status, round) || Checkers.reading(round.checkers()).isPresent()) {
      return Owner.AGENT;
    }
    // ASKING IS STOPPING, whatever status it was asked from: the session waits until its question
    // is answered.
    if (asking(status, round)) {
      return turnOf(status, round, facts);
    }
    Owner owner = waitingOn(status, hasReviewRequest, round, facts);
    if (owner == Owner.AGENT && agentSilent && !FlowRules.awaitingVerification(status)) {
      return Owner.YOU;
    }
    // A wait on the code host that nothing will look at again is a wait on the HUMAN.
    return owner == Owner.CI && pollStopped ? Owner.YOU : owner;
  }

  /** Whose turn a status ALONE means. */
  public static Owner ownerOf(TaskStatus status) {
    return turnOf(status, RoundState.NONE, Facts.defaults());
  }

  private static Attention attentionOf(
      Owner owner, TaskStatus status, RoundState round, boolean polled) {
    if (owner != Owner.YOU) {
      return Attention.NONE;
    }
    if (asking(status, round)) {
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
  private static @Nullable String ask(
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

  private static @Nullable String act(
      TaskStatus status,
      boolean hasReviewRequest,
      RoundState round,
      boolean agentSilent,
      boolean checksPending) {
    if (asking(status, round)) {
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
      case CI_POLLING -> hasReviewRequest ? "read the review" : "open the Session tab";
      case CI_FAILED -> hasReviewRequest ? "relay the failed checks" : "open the Session tab";
      case REVERTED -> hasReviewRequest ? "ship a fix" : "open the Session tab";
      // REVIEWED is already read: nothing unresolved and the checks green, so only the approval is
      // missing.
      case REVIEWED -> hasReviewRequest ? "check for the approval" : "close the task";
      case APPROVED -> approvedAct(hasReviewRequest, checksPending);
      case DEPLOY_CONFLICT -> "resolve the conflict";
      case PLAN_PENDING -> "read the plan";
      // Unreachable: both ways an agent gives these up are answered above.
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
              : "open the review request";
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
    if (FlowRules.outForReview(status) && !hasReviewRequest) {
      return Owner.YOU;
    }
    if (status == TaskStatus.REVIEW_PENDING && round.report() == AgentReport.NO_CHANGES) {
      return Owner.YOU;
    }
    return turnOf(status, round, facts);
  }

  private static Owner turnOf(TaskStatus status, RoundState round, Facts facts) {
    return Owner.of(
        Turns.next(
            status, round.report(), StopHold.NONE, round.checkers(), round.arbiter(), facts));
  }

  private static String approvedHint(Facts facts) {
    return facts.delivery().checksPending()
        ? "approved: deploy waits for the checks to read green on the head"
        : "approved: deploy or done";
  }

  private static boolean arbiterReading(TaskStatus status, RoundState round) {
    return FlowRules.readByTheArbiter(status) && round.arbiterReading();
  }

  private static boolean asking(TaskStatus status, RoundState round) {
    return asking(status, round.report());
  }

  /** A closed task's leftover message is not a question anybody still owes an answer to. */
  public static boolean asking(TaskStatus status, AgentReport report) {
    return report.asks() && status != TaskStatus.DONE;
  }

  /** A question put before the turn began was answered by the prompt that began it. */
  public static boolean endsUnreported(TaskStatus status) {
    return ownerOf(status) == Owner.AGENT && !FlowRules.awaitingVerification(status);
  }

  /** Where the tree, not the status, tells whether a turn did work nobody reported. */
  public static boolean endsOnTheTree(TaskStatus status) {
    return status != TaskStatus.REVERTED
        && status != TaskStatus.DEPLOY_CONFLICT
        && status != TaskStatus.DONE;
  }

  private static @Nullable TaskAction primaryOf(
      TaskStatus status,
      boolean hasReviewRequest,
      RoundState round,
      boolean polled,
      boolean checksPending) {
    // The answer is what unblocks the session, whatever state-changing verb the status would
    // advise.
    if (asking(status, round)) {
      return TaskAction.FOCUS;
    }
    if (arbiterReading(status, round)) {
      return null;
    }
    return primaryOf(
        status, hasReviewRequest, round.report(), round.draftedReplies(), polled, checksPending);
  }

  private static @Nullable TaskAction primaryOf(
      TaskStatus status,
      boolean hasReviewRequest,
      AgentReport report,
      boolean draftedReplies,
      boolean polled,
      boolean checksPending) {
    return switch (status) {
      case NEW, PLAN_PENDING, IN_PROGRESS, VERIFYING, SHIPPING -> TaskAction.FOCUS;
      case REVIEW_PENDING -> reviewPendingPrimary(hasReviewRequest, report, draftedReplies, polled);
      case CI_POLLING, CI_FAILED -> hasReviewRequest ? TaskAction.SWEEP : TaskAction.FOCUS;
      case REVIEWED -> reviewedPrimary(hasReviewRequest, polled);
      // With no request there is nothing to land.
      case APPROVED -> approvedPrimary(hasReviewRequest, checksPending);
      case DEPLOY_CONFLICT -> TaskAction.DEPLOY;
      case DEPLOYED -> TaskAction.DONE;
      // Not DONE: something was rolled back, so the expected next move is a fix, not a close.
      case REVERTED -> hasReviewRequest ? TaskAction.SHIP : TaskAction.FOCUS;
      case DONE -> null;
    };
  }

  // Shipping a round that changed nothing commits nothing, unless replies wait or no request exists
  // yet.
  private static @Nullable TaskAction reviewPendingPrimary(
      boolean hasReviewRequest, AgentReport report, boolean draftedReplies, boolean polled) {
    return switch (report) {
      // Nothing polling means nothing will read the threads this round waits on, so the read is the
      // move.
      case NO_CHANGES ->
          draftedReplies || !hasReviewRequest ? TaskAction.SHIP : polled ? null : TaskAction.SWEEP;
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

  // Nothing is highlighted while a poller watches for the approval: a highlight would read as
  // approved.
  private static @Nullable TaskAction reviewedPrimary(boolean hasReviewRequest, boolean polled) {
    if (!hasReviewRequest) {
      return TaskAction.DONE;
    }
    return polled ? null : TaskAction.SWEEP;
  }

  private static String askingHint(TaskStatus status, RoundState round) {
    if (turnOf(status, round, Facts.defaults()) == Owner.AGENT) {
      return "the Master is answering the session; no action required";
    }
    // At REVIEW_PENDING the round is already back, so the answer is followed by a ship.
    return status == TaskStatus.REVIEW_PENDING
        ? "read the round and the question it left in the Session tab, then ship"
        : "answer the question in the Session tab";
  }

  /** One line of prose, for a hint line or a button tooltip. */
  private static String hint(
      TaskStatus status,
      boolean hasReviewRequest,
      RoundState round,
      boolean agentSilent,
      boolean polled,
      Facts facts) {
    if (arbiterReading(status, round)) {
      return "the Master is reading this round; no action required";
    }
    if (asking(status, round)) {
      return askingHint(status, round);
    }
    if (ownerOf(status) == Owner.AGENT && agentSilent) {
      return "agent stopped without reporting: see why in the Session tab, or respawn";
    }
    return switch (status) {
      case NEW, IN_PROGRESS -> "agent is working; no action required";
      case VERIFYING -> "jagt is running this project's checks";
      case PLAN_PENDING -> "a plan is waiting in `plan.md`; read it, then approve it";
      case REVIEW_PENDING -> reviewPendingHint(hasReviewRequest, round, polled);
      case SHIPPING -> "agent is committing and pushing; wait";
      case CI_POLLING -> ciPollingHint(hasReviewRequest, polled);
      case CI_FAILED ->
          hasReviewRequest
              ? "sweep relays the failure to the agent"
              : "no review request to read the failure from; see the Session tab";
      case REVIEWED -> reviewedHint(hasReviewRequest, polled, facts.reach().requireApproval());
      case APPROVED -> approvedHint(facts);
      case DEPLOY_CONFLICT ->
          facts.delivery().revertConflict()
              ? "resolve the conflict in the revert worktree, git add, then revert"
              : "resolve the conflict in the deploy worktree, git add, then deploy";
      case DEPLOYED -> "done closes the task; ship again to deploy further changes";
      case REVERTED ->
          hasReviewRequest
              ? "the deploy was reverted: ship a fix, or done to close"
              : "the deploy was reverted and no request is open; see the Session tab";
      case DONE -> "closed";
    };
  }

  private static String reviewPendingHint(
      boolean hasReviewRequest, RoundState round, boolean polled) {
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

  // A ship is not offered without a request (`FlowRules` gates it on one), so neither is it
  // advised.
  private static String ciPollingHint(boolean hasReviewRequest, boolean polled) {
    if (!hasReviewRequest) {
      return "no review request on this task; see the Session tab";
    }
    return polled ? "waiting for comments and checks; sweep reads them now" : notPollingHint();
  }

  // The checks are NOT asserted here: a red run on a round that came back clean leaves the status
  // alone.
  private static String reviewedHint(
      boolean hasReviewRequest, boolean polled, boolean requireApproval) {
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
