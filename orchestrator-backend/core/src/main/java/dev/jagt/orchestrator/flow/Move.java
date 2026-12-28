package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.Phase;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

  private static final Map<TaskStatus, Phase> PHASES =
      Map.ofEntries(
          Map.entry(TaskStatus.NEW, Phase.BUILD),
          Map.entry(TaskStatus.PLAN_PENDING, Phase.BUILD),
          Map.entry(TaskStatus.IN_PROGRESS, Phase.BUILD),
          Map.entry(TaskStatus.REVIEW_PENDING, Phase.REVIEW),
          Map.entry(TaskStatus.VERIFYING, Phase.CHECK),
          Map.entry(TaskStatus.SHIPPING, Phase.CHECK),
          Map.entry(TaskStatus.CI_POLLING, Phase.CHECK),
          Map.entry(TaskStatus.CI_FAILED, Phase.CHECK),
          Map.entry(TaskStatus.REVIEWED, Phase.READY),
          Map.entry(TaskStatus.APPROVED, Phase.READY),
          Map.entry(TaskStatus.DEPLOYED, Phase.DEPLOY),
          Map.entry(TaskStatus.DEPLOY_CONFLICT, Phase.DEPLOY),
          Map.entry(TaskStatus.REVERTED, Phase.DEPLOY),
          Map.entry(TaskStatus.DONE, Phase.DONE));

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
    Move held = heldMove(rules, status, facts, round);
    if (held != null) {
      return held;
    }
    Move special = specialMove(rules, status, facts, round);
    if (special != null) {
      return special;
    }
    boolean hasReviewRequest = facts.delivery().hasReviewRequest();
    boolean polled = watch.state() == AutoReviewWatch.State.WATCHING;
    Owner owner =
        MoveOwners.ownerOf(status, hasReviewRequest, round, agentSilent, watch.stopped(), facts);
    Attention attention = MoveOwners.attentionOf(owner, status, round, polled);
    List<TaskAction> allowed = rules.allowed(status, facts);
    TaskAction primary =
        MovePrimaries.revertLeads(
            status,
            facts,
            MovePrimaries.primaryOf(
                status, hasReviewRequest, round, polled, facts.delivery().checksPending()));
    return new Move(
        phaseOf(status),
        owner,
        attention,
        MoveOwners.ask(
            status,
            hasReviewRequest,
            round,
            agentSilent,
            attention,
            facts.delivery().checksPending()),
        allowed,
        primary != null && allowed.contains(primary) ? primary : null,
        MoveHints.hint(status, hasReviewRequest, round, agentSilent, polled, facts));
  }

  private static @Nullable Move heldMove(
      FlowRules rules, TaskStatus status, Facts facts, RoundState round) {
    if (facts.workspace().gitStateChanged()) {
      return youMove(
          rules,
          status,
          facts,
          Attention.REQUIRED,
          "read what git changed",
          TaskAction.TRUST,
          "git config or hooks changed since you trusted them; read the line, then trust");
    }
    if (facts.hold().stopped()
        && facts.hold().stopIsTheArbiters()
        && round.arbiter().may(MasterRight.LIFT)) {
      return arbiterDecidesStop(rules, status, facts);
    }
    if (facts.hold().paused()) {
      return youMove(
          rules,
          status,
          facts,
          Attention.OPTIONAL,
          "you can lift the pause",
          TaskAction.LIFT,
          "you paused this task; lift your pause to let jagt move it again");
    }
    if (facts.hold().stopped()) {
      return youMove(
          rules,
          status,
          facts,
          Attention.REQUIRED,
          "lift the stop",
          TaskAction.LIFT,
          "the task is stopped; hover for why and what to check, then lift or close");
    }
    return null;
  }

  private static @Nullable Move specialMove(
      FlowRules rules, TaskStatus status, Facts facts, RoundState round) {
    if (facts.workspace().repoRequested() && asking(status, round)) {
      return youMove(
          rules,
          status,
          facts,
          Attention.REQUIRED,
          "add the repository",
          TaskAction.ADD_REPO,
          "the session asked for another repository: add it, or answer in the Session tab");
    }
    if (nothingLeftToLand(status, facts, round)) {
      return youMove(
          rules,
          status,
          facts,
          Attention.OPTIONAL,
          "you can close the task",
          TaskAction.DONE,
          "every request is merged: nothing is left to approve or deploy; done closes the task");
    }
    if (status == TaskStatus.REVIEW_PENDING
        && facts.delivery().shippedNoRequest()
        && !asking(status, round)) {
      return youMove(
          rules,
          status,
          facts,
          Attention.REQUIRED,
          "deploy it",
          TaskAction.DEPLOY,
          "shipped without a request, so no review is open: deploy it, or ship again after more"
              + " work");
    }
    return null;
  }

  private static Move youMove(
      FlowRules rules,
      TaskStatus status,
      Facts facts,
      Attention attention,
      String ask,
      TaskAction primary,
      String hint) {
    return new Move(
        phaseOf(status), Owner.YOU, attention, ask, rules.allowed(status, facts), primary, hint);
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
    return HandOverStatuses.awaitsApproval(status)
        || status == TaskStatus.REVIEW_PENDING
        || status == TaskStatus.REVERTED;
  }

  private static Phase phaseOf(TaskStatus status) {
    return Objects.requireNonNull(PHASES.get(status));
  }

  static boolean arbiterReading(TaskStatus status, RoundState round) {
    return StandInStatuses.readByTheArbiter(status) && round.arbiterReading();
  }

  static boolean asking(TaskStatus status, RoundState round) {
    return asking(status, round.report());
  }

  /** A closed task's leftover message is not a question anybody still owes an answer to. */
  public static boolean asking(TaskStatus status, AgentReport report) {
    return report.asks() && status != TaskStatus.DONE;
  }

  /** Whose turn a status ALONE means. */
  public static Owner ownerOf(TaskStatus status) {
    return MoveOwners.ownerOf(status);
  }

  /** A question put before the turn began was answered by the prompt that began it. */
  public static boolean endsUnreported(TaskStatus status) {
    return MoveOwners.ownerOf(status) == Owner.AGENT && !StageStatuses.awaitingVerification(status);
  }

  /** Where the tree, not the status, tells whether a turn did work nobody reported. */
  public static boolean endsOnTheTree(TaskStatus status) {
    return status != TaskStatus.REVERTED
        && status != TaskStatus.DEPLOY_CONFLICT
        && status != TaskStatus.DONE;
  }

  // Shipping a round that changed nothing commits nothing, unless replies wait or no request exists
  // Nothing is highlighted while a poller watches for the approval: a highlight would read as
  // A ship is not offered without a request (`FlowRules` gates it on one), so neither is it
  // The checks are NOT asserted here: a red run on a round that came back clean leaves the status
}
