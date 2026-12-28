package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.APPROVAL;
import static dev.jagt.orchestrator.flow.RegionIds.CHECKS;
import static dev.jagt.orchestrator.flow.RegionIds.DEPLOY;
import static dev.jagt.orchestrator.flow.RegionIds.INFRA;
import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.PLAN;
import static dev.jagt.orchestrator.flow.RegionIds.REPORT;
import static dev.jagt.orchestrator.flow.RegionIds.REQUEST;
import static dev.jagt.orchestrator.flow.RegionIds.SESSION;
import static dev.jagt.orchestrator.flow.RegionIds.STOP;
import static dev.jagt.orchestrator.flow.RegionIds.TURN;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOY_CONFLICT;

import dev.jagt.orchestrator.flow.deploy.ApprovalPhase;
import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.deploy.DeployPhase;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.flow.session.TurnKind;
import dev.jagt.orchestrator.task.ClosedTable;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.statechart.Active;
import dev.jagt.statechart.DataId;
import java.util.Map;
import java.util.function.Predicate;

final class LifecycleGuards {

  static final DataId<Fact> TICKED = new DataId<>("ticked", Fact.class);

  static final DataId<Fact> RED = new DataId<>("redOnHead", Fact.class);

  static final DataId<Fact> RESOLVED = new DataId<>("resolved", Fact.class);

  static final DataId<Fact> UNSHIPPED = new DataId<>("unshipped", Fact.class);

  private static final Map<TaskStatus, Predicate<Active>> CONCLUDES =
      ClosedTable.over(
          TaskStatus.class,
          Map.ofEntries(
              Map.entry(TaskStatus.APPROVED, active -> settled(active) && approved(active)),
              Map.entry(TaskStatus.REVIEWED, active -> settled(active) && !approved(active)),
              Map.entry(TaskStatus.NEW, LifecycleGuards::redRead),
              Map.entry(TaskStatus.PLAN_PENDING, LifecycleGuards::redRead),
              Map.entry(TaskStatus.IN_PROGRESS, LifecycleGuards::redRead),
              Map.entry(TaskStatus.VERIFYING, LifecycleGuards::redRead),
              Map.entry(TaskStatus.REVIEW_PENDING, LifecycleGuards::redRead),
              Map.entry(TaskStatus.SHIPPING, LifecycleGuards::redRead),
              Map.entry(TaskStatus.CI_POLLING, LifecycleGuards::redRead),
              Map.entry(TaskStatus.CI_FAILED, LifecycleGuards::redRead),
              Map.entry(TaskStatus.DEPLOY_CONFLICT, LifecycleGuards::redRead),
              Map.entry(TaskStatus.DEPLOYED, LifecycleGuards::redRead),
              Map.entry(TaskStatus.REVERTED, LifecycleGuards::redRead),
              Map.entry(TaskStatus.DONE, LifecycleGuards::redRead)));

  private LifecycleGuards() {}

  /** A tick on a deploy conflict whose live deploy no conflict holds any longer. */
  static boolean deployFreed(Active active) {
    DeployPhase deploy = active.state(DEPLOY);
    return active.datum(TICKED) == Fact.YES
        && active.state(LIFECYCLE) == DEPLOY_CONFLICT
        && active.datum(TaskOffers.LIVE_DEPLOY) == Fact.YES
        && deployInFlight(deploy);
  }

  private static boolean deployInFlight(DeployPhase deploy) {
    return deploy == DeployPhase.LANDING || deploy == DeployPhase.CHECK_ASKED;
  }

  static boolean concludes(Active active, TaskStatus to) {
    return ClosedTable.row(CONCLUDES, to).test(active);
  }

  private static boolean redRead(Active active) {
    return read(active)
        && active.state(STOP) == StopKind.NONE
        && active.datum(RED) == Fact.YES
        && active.state(INFRA) != InfraPhase.ARMED;
  }

  private static boolean approved(Active active) {
    return active.state(APPROVAL) == ApprovalPhase.APPROVED;
  }

  static boolean read(Active active) {
    return active.datum(TICKED) == Fact.YES
        && active.datum(RESOLVED) == Fact.YES
        && active.state(REQUEST) == RequestPhase.OPEN
        && active.state(CHECKS) == ChecksPhase.READ;
  }

  private static boolean settled(Active active) {
    return read(active) && heldStill(active) && shippedGreen(active);
  }

  private static boolean heldStill(Active active) {
    return active.state(STOP) == StopKind.NONE
        && active.state(PLAN) == PlanGate.OPEN
        && active.state(TURN) == TurnKind.CLOSED
        && !active.state(SESSION).working();
  }

  private static boolean shippedGreen(Active active) {
    return !StatusSets.standsThroughRead(active.state(REPORT))
        && active.datum(UNSHIPPED) != Fact.YES
        && active.datum(TaskOffers.CHECKS_GREEN) == Fact.YES;
  }
}
