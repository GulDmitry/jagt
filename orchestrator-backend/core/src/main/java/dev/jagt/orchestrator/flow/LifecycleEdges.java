package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.STOP;
import static dev.jagt.orchestrator.flow.StatusSets.OPEN;
import static dev.jagt.orchestrator.flow.StatusSets.READ;
import static dev.jagt.orchestrator.task.TaskStatus.CI_POLLING;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOYED;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOY_CONFLICT;
import static dev.jagt.orchestrator.task.TaskStatus.DONE;
import static dev.jagt.orchestrator.task.TaskStatus.IN_PROGRESS;
import static dev.jagt.orchestrator.task.TaskStatus.PLAN_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.REVERTED;
import static dev.jagt.orchestrator.task.TaskStatus.SHIPPING;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.statechart.DataId;
import dev.jagt.statechart.StatechartBuilder;
import java.util.EnumSet;
import java.util.Set;

/**
 * The lifecycle region's edges: what each outcome, report, tick and verification does to a status.
 */
final class LifecycleEdges {

  private static final DataId<Fact> RED_ON_DEPLOY = new DataId<>("redOnDeploy", Fact.class);

  private LifecycleEdges() {}

  private static void landsOn(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, TaskStatus to) {
    TaskEffect.Lands lands = new TaskEffect.Lands(to);
    for (TaskStatus from : StatusSets.landedFrom(to)) {
      chart
          .transitions()
          .always(LIFECYCLE, from)
          .whenActive(active -> LifecycleGuards.concludes(active, to))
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
    chart.states().datum(LifecycleGuards.TICKED, facts -> Fact.of(facts.ticked()));
    chart.states().datum(LifecycleGuards.RED, facts -> Fact.of(facts.redOnHead()));
    chart.states().datum(LifecycleGuards.RESOLVED, facts -> Fact.of(facts.resolved()));
    chart
        .states()
        .datum(LifecycleGuards.UNSHIPPED, facts -> Fact.of(facts.facts().workspace().unshipped()));
    chart.states().datum(RED_ON_DEPLOY, facts -> Fact.of(facts.redOnDeploy()));
    for (TaskStatus to : READ) {
      landsOn(chart, to);
    }
    chart
        .transitions()
        .always(STOP, StopKind.HOST_READ)
        .whenActive(
            active -> LifecycleGuards.read(active) && active.datum(LifecycleGuards.RED) != Fact.YES)
        .emit(new TaskEffect.ClearsStop())
        .to(StopKind.NONE);
    chart
        .transitions()
        .always(LIFECYCLE, DEPLOYED)
        .whenActive(active ->
            active.datum(LifecycleGuards.TICKED) == Fact.YES
                && active.datum(RED_ON_DEPLOY) == Fact.YES)
        .emit(new TaskEffect.Lands(DEPLOY_CONFLICT))
        .to(DEPLOY_CONFLICT);
    chart
        .transitions()
        .always(LIFECYCLE, DEPLOY_CONFLICT)
        .whenActive(LifecycleGuards::deployFreed)
        .emit(new TaskEffect.Lands(DEPLOYED))
        .to(DEPLOYED);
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
        ReportEdges.edge(
            chart,
            status,
            "remove-repo RELAYED",
            TaskMove.Ran.class,
            new TaskMove.Ran(TaskAction.REMOVE_REPO, Outcome.Kind.RELAYED)::equals,
            status));
    TaskOffers.HAND_OFF_FROM.forEach(status ->
        ReportEdges.edge(
            chart,
            status,
            "hand-off RELAYED",
            TaskMove.Ran.class,
            new TaskMove.Ran(TaskAction.HAND_OFF, Outcome.Kind.RELAYED)::equals,
            status));
    EnumSet.of(DEPLOYED, DEPLOY_CONFLICT)
        .forEach(status ->
            ReportEdges.edge(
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
    ReportEdges.edges(
        chart,
        from,
        action.id() + " " + outcome,
        TaskMove.Ran.class,
        new TaskMove.Ran(action, outcome)::equals,
        to);
  }
}
