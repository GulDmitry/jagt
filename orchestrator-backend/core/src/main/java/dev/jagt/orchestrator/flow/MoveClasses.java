package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.APPROVAL;
import static dev.jagt.orchestrator.flow.RegionIds.CHECKS;
import static dev.jagt.orchestrator.flow.RegionIds.DEPLOY;
import static dev.jagt.orchestrator.flow.RegionIds.GIT;
import static dev.jagt.orchestrator.flow.RegionIds.INFRA;
import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.PLAN;
import static dev.jagt.orchestrator.flow.RegionIds.REPO;
import static dev.jagt.orchestrator.flow.RegionIds.REPORT;
import static dev.jagt.orchestrator.flow.RegionIds.REQUEST;
import static dev.jagt.orchestrator.flow.RegionIds.SESSION;
import static dev.jagt.orchestrator.flow.RegionIds.STOP;
import static dev.jagt.orchestrator.flow.RegionIds.TURN;

import dev.jagt.orchestrator.flow.deploy.DeployPhase;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.repo.GitPhase;
import dev.jagt.orchestrator.flow.repo.RepoPhase;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.statechart.RegionId;
import dev.jagt.statechart.StatechartBuilder;
import java.util.EnumSet;
import java.util.Set;

/**
 * Which regions each kind of move is the concern of, and what it does in every state of them that
 * no edge takes it in.
 */
final class MoveClasses {

  private MoveClasses() {}

  static void declare(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.classes().moves(TaskMove.class);
    chart.classes().addressed(TaskMove.ApprovalAsked.class, PLAN);
    chart.classes().addressed(HostMove.ApprovalRead.class, APPROVAL);
    chart.classes().addressed(TaskMove.Autoplanned.class, PLAN);
    chart.classes().addressed(HostMove.ChecksRead.class, CHECKS);
    chart.classes().addressed(HostMove.ChecksUnread.class, CHECKS);
    chart.classes().addressed(TaskMove.DeployStepped.class, DEPLOY);
    chart.classes().addressed(TaskMove.Escalated.class, STOP);
    chart.classes().addressed(TaskMove.GitChanged.class, GIT);
    chart.classes().addressed(TaskMove.GitRepoJoined.class, GIT);
    chart.classes().addressed(TaskMove.GitTrusted.class, GIT);
    chart.classes().addressed(HostMove.HeadSeen.class, CHECKS, INFRA);
    chart.classes().addressed(HostMove.InfraArmed.class, INFRA);
    chart.classes().addressed(HostMove.InfraCleared.class, INFRA);
    chart.classes().addressed(HostMove.InfraSent.class, INFRA);
    chart.classes().addressed(TaskMove.Lifted.class, STOP);
    chart.classes().addressed(HostMove.MergedByGit.class, REQUEST);
    chart.classes().addressed(HostMove.MergedByHost.class, REQUEST);
    chart.classes().addressed(TaskMove.NoPlanDeclared.class, PLAN);
    chart.classes().addressed(TaskMove.Offers.class, LIFECYCLE);
    chart.classes().addressed(TaskMove.Placed.class, REPO);
    chart.classes().addressed(TaskMove.PlanApproved.class, PLAN);
    chart.classes().addressed(TaskMove.PlanAsked.class, PLAN);
    chart.classes().addressed(TaskMove.Ran.class, LIFECYCLE);
    chart.classes().addressed(TaskMove.Relayed.class, PLAN, TURN);
    chart.classes().addressed(TaskMove.RepoAsked.class, REPO);
    chart.classes().addressed(TaskMove.RepoAttached.class, REPO, REQUEST);
    chart.classes().addressed(TaskMove.RepoLeft.class, DEPLOY, LIFECYCLE, REQUEST);
    chart.classes().addressed(TaskMove.RepoUnasked.class, REPO);
    chart.classes().addressed(TaskMove.Reported.class, LIFECYCLE);
    chart.classes().addressed(HostMove.RequestLinked.class, APPROVAL, CHECKS, INFRA, REQUEST);
    chart.classes().addressed(TaskMove.RequestReplaced.class, STOP);
    chart.classes().addressed(TaskMove.Said.class, REPORT);
    chart.classes().addressed(TaskMove.SessionStartedOver.class, SESSION);
    chart.classes().addressed(TaskMove.Signed.class, SESSION);
    chart.classes().addressed(TaskMove.Stamped.class, REPORT);
    chart.classes().addressed(TaskMove.StopEnded.class, STOP);
    chart.classes().addressed(TaskMove.StopSet.class, STOP);
    chart.classes().addressed(TaskMove.StopRetyped.class, STOP);
    chart.classes().addressed(TaskMove.TurnClosed.class, TURN);
    chart.classes().addressed(TaskMove.Ticked.class, LIFECYCLE);
    chart.classes().addressed(TaskMove.TurnRestored.class, TURN);
    chart.classes().addressed(TaskMove.Verified.class, LIFECYCLE, REPORT);
    chart.classes().addressed(TaskMove.StopTriaged.class, STOP);
    chart.classes().addressed(TaskMove.Told.class, PLAN);
    chart.classes().addressed(TaskMove.ToldPoint.class, PLAN);
    chart.classes().addressed(TaskMove.Untold.class, PLAN);
    chart.classes().addressed(TaskMove.ThreadsRead.class, CHECKS);
    chart.classes().addressed(TaskMove.HolderFirst.class, REPO);
    chart.classes().addressed(TaskMove.TrustNarrowed.class, GIT);
    bookkeeping(chart);
    roleOwned(chart);
    lifecycle(chart);
    progress(chart);
    delivery(chart);
  }

  private static void roleOwned(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.classes().ownedByRole(TaskMove.MasterNoted.class, RegionRole.Kind.ARBITER.name());
    chart.classes().ownedByRole(TaskMove.Checked.ReadEnded.class, RegionRole.Kind.CHECKER.name());
    chart.classes().ownedByRole(TaskMove.Checked.Passed.class, RegionRole.Kind.CHECKER.name());
    chart.classes().ownedByRole(TaskMove.Checked.RoundSent.class, RegionRole.Kind.CHECKER.name());
    chart
        .classes()
        .ownedByRole(TaskMove.Checked.RoundDeclined.class, RegionRole.Kind.CHECKER.name());
  }

  private static void bookkeeping(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.classes().bookkeeping(Bookkeeping.Marked.class);
    chart.classes().bookkeeping(Bookkeeping.Unmarked.class);
    chart.classes().bookkeeping(Bookkeeping.ShipTreeKept.class);
    chart.classes().bookkeeping(Bookkeeping.Refused.class);
    chart.classes().bookkeeping(Bookkeeping.UsageCharged.class);
    chart.classes().bookkeeping(Bookkeeping.SpendCounted.class);
    chart.classes().bookkeeping(Bookkeeping.WaitsNoted.class);
    chart.classes().bookkeeping(Bookkeeping.UnreadNoted.class);
    chart.classes().bookkeeping(Bookkeeping.UnreadCleared.class);
    chart.classes().bookkeeping(Bookkeeping.FreshStartsSet.class);
    chart.classes().bookkeeping(Bookkeeping.PartsSet.class);
    chart.classes().bookkeeping(Bookkeeping.StopOwed.class);
    chart.classes().bookkeeping(Bookkeeping.BaseBranchSet.class);
    chart.classes().bookkeeping(Bookkeeping.ProbesRecorded.class);
    chart.classes().bookkeeping(Bookkeeping.UnverifiedAdded.class);
    chart.classes().bookkeeping(Bookkeeping.TrackerPostKept.class);
    chart.classes().bookkeeping(Bookkeeping.TrackerPostMoved.class);
    chart.classes().bookkeeping(Bookkeeping.WithholdingSet.class);
    chart.classes().bookkeeping(Bookkeeping.PolledAt.class);
    chart.classes().bookkeeping(Bookkeeping.ShelfSet.class);
    chart.classes().bookkeeping(Bookkeeping.InstructionAdded.class);
    chart.classes().bookkeeping(Bookkeeping.InstructionsRead.class);
    chart.classes().bookkeeping(Bookkeeping.DeliveryDue.class);
    chart.classes().bookkeeping(Bookkeeping.DeliverySettled.class);
  }

  private static void lifecycle(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    ignored(
        chart,
        TaskMove.Ticked.class,
        LIFECYCLE,
        "a tick carries the stored facts to the eventless edges and takes no edge of its own",
        EnumSet.allOf(TaskStatus.class));
    ignored(
        chart,
        TaskMove.RepoLeft.class,
        LIFECYCLE,
        "a repository leaving moves the status only where the deploy stands in conflict on it",
        EnumSet.of(
            TaskStatus.APPROVED,
            TaskStatus.CI_FAILED,
            TaskStatus.CI_POLLING,
            TaskStatus.DEPLOYED,
            TaskStatus.DONE,
            TaskStatus.IN_PROGRESS,
            TaskStatus.NEW,
            TaskStatus.PLAN_PENDING,
            TaskStatus.REVERTED,
            TaskStatus.REVIEW_PENDING,
            TaskStatus.REVIEWED,
            TaskStatus.SHIPPING,
            TaskStatus.VERIFYING));
    ignored(
        chart,
        TaskMove.Verified.class,
        LIFECYCLE,
        "only a hand-back waiting at verification takes the verification result",
        EnumSet.of(
            TaskStatus.APPROVED,
            TaskStatus.CI_FAILED,
            TaskStatus.CI_POLLING,
            TaskStatus.DEPLOY_CONFLICT,
            TaskStatus.DEPLOYED,
            TaskStatus.DONE,
            TaskStatus.IN_PROGRESS,
            TaskStatus.NEW,
            TaskStatus.PLAN_PENDING,
            TaskStatus.REVERTED,
            TaskStatus.REVIEW_PENDING,
            TaskStatus.REVIEWED,
            TaskStatus.SHIPPING));
    refused(
        chart,
        TaskMove.Ran.class,
        LIFECYCLE,
        "a closed task presses nothing",
        EnumSet.of(TaskStatus.DONE));
    refused(
        chart,
        TaskMove.Reported.class,
        LIFECYCLE,
        "a closed task is reported to",
        EnumSet.of(TaskStatus.DONE));
  }

  private static void progress(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    ignored(
        chart,
        TaskMove.Escalated.class,
        STOP,
        "only a stop that ends on a lift, or one re-typed unowned from it, is escalated to the next"
            + " model tier",
        EnumSet.of(
            StopKind.NONE,
            StopKind.HOST_READ,
            StopKind.SESSION_REPORT,
            StopKind.DEPLOY_READ,
            StopKind.INPUT_READ,
            StopKind.VERIFY_READ,
            StopKind.PAUSE));
    ignored(
        chart,
        TaskMove.StopSet.class,
        STOP,
        "where a stop already stands, it stands alone",
        EnumSet.of(
            StopKind.LIFT,
            StopKind.HOST_READ,
            StopKind.SESSION_REPORT,
            StopKind.DEPLOY_READ,
            StopKind.INPUT_READ,
            StopKind.VERIFY_READ,
            StopKind.OWNED,
            StopKind.PAUSE));
    ignored(
        chart,
        TaskMove.StopRetyped.class,
        STOP,
        "only a loop the Master left is re-typed in place",
        EnumSet.of(
            StopKind.NONE,
            StopKind.HOST_READ,
            StopKind.DEPLOY_READ,
            StopKind.INPUT_READ,
            StopKind.VERIFY_READ,
            StopKind.OWNED,
            StopKind.PAUSE));
    ignored(
        chart,
        TaskMove.RequestReplaced.class,
        STOP,
        "a new request voids only a stop counted on a request; a pause is the human's",
        EnumSet.of(StopKind.NONE, StopKind.PAUSE));
    ignored(
        chart,
        TaskMove.StopEnded.class,
        STOP,
        "a read ends only a stop that ends on one; a pause ends by a lift",
        EnumSet.of(StopKind.NONE, StopKind.PAUSE));
    ignored(
        chart,
        TaskMove.Autoplanned.class,
        PLAN,
        "a gate already shut, or one the human asked for, stays as it is",
        EnumSet.of(PlanGate.CLOSED, PlanGate.REQUIRED));
    ignored(
        chart,
        TaskMove.ApprovalAsked.class,
        PLAN,
        "an open gate has no plan to approve",
        EnumSet.of(PlanGate.OPEN));
    ignored(
        chart,
        TaskMove.NoPlanDeclared.class,
        PLAN,
        "a session declares needless only a gate jagt shut; one the human asked for stays",
        EnumSet.of(PlanGate.OPEN, PlanGate.REQUIRED));
    ignored(
        chart,
        TaskMove.PlanApproved.class,
        PLAN,
        "an open gate has no plan to approve",
        EnumSet.of(PlanGate.OPEN));
    ignored(
        chart,
        TaskMove.PlanAsked.class,
        PLAN,
        "the human already asked for a plan",
        EnumSet.of(PlanGate.REQUIRED));
    ignored(
        chart,
        TaskMove.Relayed.class,
        PLAN,
        "a round past the plan opens only a shut gate; a required one waits for approval",
        EnumSet.of(PlanGate.OPEN, PlanGate.REQUIRED));
    ignored(
        chart,
        TaskMove.Verified.class,
        REPORT,
        "no question or permission stands to clear",
        EnumSet.of(AgentReport.PLAIN));
  }

  private static void delivery(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    ignored(
        chart,
        TaskMove.RepoLeft.class,
        DEPLOY,
        "a repository leaving matters to the deploy only where it was handed back",
        EnumSet.of(
            DeployPhase.NONE, DeployPhase.LANDING, DeployPhase.REVERTING, DeployPhase.CHECK_ASKED));
    ignored(
        chart,
        TaskMove.GitChanged.class,
        GIT,
        "nothing was trusted yet, so nothing can have changed",
        EnumSet.of(GitPhase.UNREAD));
    ignored(
        chart,
        TaskMove.GitRepoJoined.class,
        GIT,
        "nothing was trusted yet for a repository to join",
        EnumSet.of(GitPhase.UNREAD));
    ignored(
        chart,
        HostMove.HeadSeen.class,
        INFRA,
        "a new head forgets only an armed re-run",
        EnumSet.of(InfraPhase.NONE, InfraPhase.SENT, InfraPhase.SPENT));
    ignored(
        chart,
        TaskMove.RepoUnasked.class,
        REPO,
        "no repository was asked for",
        EnumSet.of(RepoPhase.NONE));
    ignored(
        chart,
        TaskMove.RepoAttached.class,
        REQUEST,
        "the round is already open",
        EnumSet.of(RequestPhase.OPEN));
  }

  private static <S extends Enum<S>> void ignored(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      Class<? extends TaskMove> kind,
      RegionId<S> region,
      String why,
      Set<S> states) {
    chart.classes().ignores(region, kind, states, why);
  }

  private static <S extends Enum<S>> void refused(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      Class<? extends TaskMove> kind,
      RegionId<S> region,
      String named,
      Set<S> states) {
    chart.classes().refuses(region, kind, states, named);
  }
}
