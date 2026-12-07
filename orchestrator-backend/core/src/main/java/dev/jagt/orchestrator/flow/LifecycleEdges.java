package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.APPROVAL;
import static dev.jagt.orchestrator.flow.ChartRegions.CHECKS;
import static dev.jagt.orchestrator.flow.ChartRegions.DEPLOY;
import static dev.jagt.orchestrator.flow.ChartRegions.INFRA;
import static dev.jagt.orchestrator.flow.ChartRegions.LIFECYCLE;
import static dev.jagt.orchestrator.flow.ChartRegions.PLAN;
import static dev.jagt.orchestrator.flow.ChartRegions.REPORT;
import static dev.jagt.orchestrator.flow.ChartRegions.REQUEST;
import static dev.jagt.orchestrator.flow.ChartRegions.SESSION;
import static dev.jagt.orchestrator.flow.ChartRegions.STOP;
import static dev.jagt.orchestrator.flow.ChartRegions.TURN;
import static dev.jagt.orchestrator.flow.StatusSets.BEFORE_THE_CODE;
import static dev.jagt.orchestrator.flow.StatusSets.BEFORE_VERDICT;
import static dev.jagt.orchestrator.flow.StatusSets.HELD;
import static dev.jagt.orchestrator.flow.StatusSets.OPEN;
import static dev.jagt.orchestrator.flow.StatusSets.READ;
import static dev.jagt.orchestrator.flow.StatusSets.REPORTED;
import static dev.jagt.orchestrator.task.TaskStatus.CI_POLLING;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOYED;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOY_CONFLICT;
import static dev.jagt.orchestrator.task.TaskStatus.DONE;
import static dev.jagt.orchestrator.task.TaskStatus.IN_PROGRESS;
import static dev.jagt.orchestrator.task.TaskStatus.PLAN_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.REVERTED;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEWED;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEW_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.SHIPPING;
import static dev.jagt.orchestrator.task.TaskStatus.VERIFYING;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.ApprovalPhase;
import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.deploy.DeployPhase;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.flow.session.TurnKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.statechart.Active;
import dev.jagt.statechart.DataId;
import dev.jagt.statechart.Guard;
import dev.jagt.statechart.StatechartBuilder;
import dev.jagt.statechart.TransitionBuilder;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The lifecycle region's edges: what each outcome, report, tick and verification does to a status.
 */
final class LifecycleEdges {

  private static final Set<TaskStatus> PAST_THE_PLAN =
      EnumSet.of(SHIPPING, REVIEW_PENDING, CI_POLLING);

  private static final Guard<TaskMove> PLAN_IS_OPEN =
      (active, _) -> active.state(PLAN) == PlanGate.OPEN;

  private static final DataId<Fact> TICKED = new DataId<>("ticked", Fact.class);

  private static final DataId<Fact> RED = new DataId<>("redOnHead", Fact.class);

  private static final DataId<Fact> RESOLVED = new DataId<>("resolved", Fact.class);

  private static final DataId<Fact> UNSHIPPED = new DataId<>("unshipped", Fact.class);

  private static final DataId<Fact> RED_ON_DEPLOY = new DataId<>("redOnDeploy", Fact.class);

  private LifecycleEdges() {}

  private static void landsOn(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, TaskStatus to) {
    TaskEffect.Lands lands = new TaskEffect.Lands(to);
    for (TaskStatus from : StatusSets.landedFrom(to)) {
      chart
          .transitions()
          .always(LIFECYCLE, from)
          .whenActive(active -> concludes(active, to))
          .emit(lands)
          .to(to);
    }
  }

  /**
   * A task whose stored facts conclude a read lands there, whatever read it missed: green checks
   * land a quiet session's task on its approval, red ones a task waiting on the host. A host-read
   * stop ends on stored checks listed and not red. A deploy held by red pipelines hands a task live
   * on the deploy branch back; a live deploy no conflict holds any longer takes it again.
   */
  static void settles(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().datum(TICKED, facts -> Fact.of(facts.ticked()));
    chart.states().datum(RED, facts -> Fact.of(facts.redOnHead()));
    chart.states().datum(RESOLVED, facts -> Fact.of(facts.resolved()));
    chart.states().datum(UNSHIPPED, facts -> Fact.of(facts.facts().workspace().unshipped()));
    chart.states().datum(RED_ON_DEPLOY, facts -> Fact.of(facts.redOnDeploy()));
    for (TaskStatus to : READ) {
      landsOn(chart, to);
    }
    chart
        .transitions()
        .always(STOP, StopKind.HOST_READ)
        .whenActive(active -> read(active) && active.datum(RED) != Fact.YES)
        .emit(new TaskEffect.ClearsStop())
        .to(StopKind.NONE);
    chart
        .transitions()
        .always(LIFECYCLE, DEPLOYED)
        .whenActive(
            active -> active.datum(TICKED) == Fact.YES && active.datum(RED_ON_DEPLOY) == Fact.YES)
        .emit(new TaskEffect.Lands(DEPLOY_CONFLICT))
        .to(DEPLOY_CONFLICT);
    chart
        .transitions()
        .always(LIFECYCLE, DEPLOY_CONFLICT)
        .whenActive(LifecycleEdges::deployFreed)
        .emit(new TaskEffect.Lands(DEPLOYED))
        .to(DEPLOYED);
  }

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

  private static boolean concludes(Active active, TaskStatus to) {
    return switch (to) {
      case APPROVED -> settled(active) && approved(active);
      case REVIEWED -> settled(active) && !approved(active);
      default ->
          read(active)
              && active.state(STOP) == StopKind.NONE
              && active.datum(RED) == Fact.YES
              && active.state(INFRA) != InfraPhase.ARMED;
    };
  }

  private static boolean approved(Active active) {
    return active.state(APPROVAL) == ApprovalPhase.APPROVED;
  }

  private static boolean read(Active active) {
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
        && active.state(SESSION) != SessionPhase.WORKING;
  }

  private static boolean shippedGreen(Active active) {
    return !StatusSets.standsThroughRead(active.state(REPORT))
        && active.datum(UNSHIPPED) != Fact.YES
        && active.datum(TaskOffers.CHECKS_GREEN) == Fact.YES;
  }

  static void ran(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    ran(chart, TaskAction.SHIP, Outcome.Kind.OK, CI_POLLING, TaskOffers.SHIP_FROM);
    ran(chart, TaskAction.SHIP, Outcome.Kind.RELAYED, SHIPPING, TaskOffers.SHIP_FROM);
    ran(
        chart,
        TaskAction.APPROVE_PLAN,
        Outcome.Kind.RELAYED,
        IN_PROGRESS,
        TaskOffers.APPROVE_PLAN_FROM);
    ran(
        chart,
        TaskAction.ADD_REPO,
        Outcome.Kind.RELAYED,
        IN_PROGRESS,
        EnumSet.complementOf(EnumSet.of(PLAN_PENDING, DEPLOYED, DEPLOY_CONFLICT, REVERTED, DONE)));
    TaskOffers.REMOVE_REPO_FROM.forEach(status ->
        edge(
            chart,
            status,
            "remove-repo RELAYED",
            TaskMove.Ran.class,
            new TaskMove.Ran(TaskAction.REMOVE_REPO, Outcome.Kind.RELAYED)::equals,
            status));
    TaskOffers.HAND_OFF_FROM.forEach(status ->
        edge(
            chart,
            status,
            "hand-off RELAYED",
            TaskMove.Ran.class,
            new TaskMove.Ran(TaskAction.HAND_OFF, Outcome.Kind.RELAYED)::equals,
            status));
    EnumSet.of(DEPLOYED, DEPLOY_CONFLICT)
        .forEach(status ->
            edge(
                chart,
                status,
                "revert RELAYED",
                TaskMove.Ran.class,
                new TaskMove.Ran(TaskAction.REVERT, Outcome.Kind.RELAYED)::equals,
                status));
    ran(chart, TaskAction.DEPLOY, Outcome.Kind.OK, DEPLOYED, TaskOffers.DEPLOY_FROM);
    ran(chart, TaskAction.DEPLOY, Outcome.Kind.CONFLICT, DEPLOY_CONFLICT, TaskOffers.DEPLOY_FROM);
    ran(chart, TaskAction.REVERT, Outcome.Kind.OK, REVERTED, OPEN);
    ran(chart, TaskAction.REVERT, Outcome.Kind.CONFLICT, DEPLOY_CONFLICT, TaskOffers.DEPLOY_FROM);
    ran(
        chart,
        TaskAction.REVERT,
        Outcome.Kind.PARTIAL,
        DEPLOYED,
        EnumSet.complementOf(EnumSet.of(DEPLOY_CONFLICT, DONE)));
    ran(chart, TaskAction.DONE, Outcome.Kind.GONE, DONE, OPEN);
  }

  private static void ran(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      TaskAction action,
      Outcome.Kind outcome,
      TaskStatus to,
      Set<TaskStatus> from) {
    edges(
        chart,
        from,
        action.id() + " " + outcome,
        TaskMove.Ran.class,
        new TaskMove.Ran(action, outcome)::equals,
        to);
  }

  static void reports(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    for (TaskStatus to : REPORTED) {
      Set<TaskStatus> free = EnumSet.noneOf(TaskStatus.class);
      OPEN.stream().filter(from -> mayReport(from, to) && !HELD.contains(from)).forEach(free::add);
      Guard<TaskMove> open = PAST_THE_PLAN.contains(to) ? PLAN_IS_OPEN : (_, _) -> true;
      if (to == REVIEW_PENDING) {
        edges(
            chart,
            free,
            "report " + to + " owing verification",
            TaskMove.Reported.class,
            reportOf(to, true),
            open,
            VERIFYING);
      }
      edges(chart, free, "report " + to, TaskMove.Reported.class, reportOf(to, false), open, to);
      HELD.stream()
          .filter(held -> mayReport(held, to))
          .forEach(held ->
              edge(
                  chart, held, "report " + to, TaskMove.Reported.class, reportOf(to, false), held));
    }
  }

  private static Predicate<TaskMove> reportOf(TaskStatus to, boolean owedOnly) {
    return move ->
        move instanceof TaskMove.Reported report
            && report.status() == to
            && (!owedOnly || report.verificationOwed());
  }

  private static boolean mayReport(TaskStatus from, TaskStatus to) {
    return (to != PLAN_PENDING || BEFORE_THE_CODE.contains(from))
        && (to != CI_POLLING || BEFORE_VERDICT.contains(from));
  }

  private static void edges(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      Set<TaskStatus> from,
      String label,
      Class<? extends TaskMove> kind,
      Predicate<TaskMove> matches,
      TaskStatus to) {
    edges(chart, from, label, kind, matches, (_, _) -> true, to);
  }

  private static void edges(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      Set<TaskStatus> from,
      String label,
      Class<? extends TaskMove> kind,
      Predicate<TaskMove> matches,
      Guard<TaskMove> when,
      TaskStatus to) {
    if (!from.isEmpty()) {
      chart
          .groups()
          .onMatching(LIFECYCLE, from, kind, label, matches)
          .when(when)
          .emit(new TaskEffect.Lands(to))
          .to(to);
    }
  }

  private static void edge(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      TaskStatus from,
      String label,
      Class<? extends TaskMove> kind,
      Predicate<TaskMove> matches,
      TaskStatus to) {
    TransitionBuilder<TaskMove, ChartFacts, TaskEffect, TaskStatus> edge =
        chart
            .transitions()
            .onMatching(LIFECYCLE, from, kind, label, matches)
            .emit(new TaskEffect.Lands(to));
    if (from == to) {
      edge.internal();
    } else {
      edge.to(to);
    }
  }

  static void conflicts(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    edge(
        chart,
        DEPLOY_CONFLICT,
        "conflicted repository left",
        TaskMove.RepoLeft.class,
        move -> move instanceof TaskMove.RepoLeft left && left.landsTheTask(),
        DEPLOYED);
    edge(
        chart,
        DEPLOY_CONFLICT,
        "conflicted repository left, nothing landed",
        TaskMove.RepoLeft.class,
        move -> move instanceof TaskMove.RepoLeft left && left.returnsTheTask(),
        REVIEWED);
  }

  static void verification(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    edge(
        chart,
        VERIFYING,
        "verified",
        TaskMove.Verified.class,
        new TaskMove.Verified(true)::equals,
        REVIEW_PENDING);
    edge(
        chart,
        VERIFYING,
        "verification failed",
        TaskMove.Verified.class,
        new TaskMove.Verified(false)::equals,
        IN_PROGRESS);
  }
}
