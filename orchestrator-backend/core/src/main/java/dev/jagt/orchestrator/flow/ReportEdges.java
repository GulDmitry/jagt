package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.PLAN;
import static dev.jagt.orchestrator.flow.StatusSets.BEFORE_THE_CODE;
import static dev.jagt.orchestrator.flow.StatusSets.BEFORE_VERDICT;
import static dev.jagt.orchestrator.flow.StatusSets.HANDED_ON;
import static dev.jagt.orchestrator.flow.StatusSets.HELD;
import static dev.jagt.orchestrator.flow.StatusSets.OPEN;
import static dev.jagt.orchestrator.flow.StatusSets.REPORTED;
import static dev.jagt.orchestrator.task.TaskStatus.CI_POLLING;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOYED;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOY_CONFLICT;
import static dev.jagt.orchestrator.task.TaskStatus.IN_PROGRESS;
import static dev.jagt.orchestrator.task.TaskStatus.PLAN_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEWED;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEW_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.SHIPPING;
import static dev.jagt.orchestrator.task.TaskStatus.VERIFYING;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.statechart.Guard;
import dev.jagt.statechart.StatechartBuilder;
import dev.jagt.statechart.TransitionBuilder;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

final class ReportEdges {

  private static final Set<TaskStatus> PAST_THE_PLAN =
      EnumSet.of(SHIPPING, REVIEW_PENDING, CI_POLLING);

  private static final Guard<TaskMove> PLAN_IS_OPEN =
      (active, _) -> active.state(PLAN) == PlanGate.OPEN;

  private ReportEdges() {}

  static void reports(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    for (TaskStatus to : REPORTED) {
      Set<TaskStatus> free = EnumSet.noneOf(TaskStatus.class);
      OPEN.stream().filter(from -> mayReport(from, to) && !HELD.contains(from)).forEach(free::add);
      Guard<TaskMove> open = PAST_THE_PLAN.contains(to) ? PLAN_IS_OPEN : (_, _) -> true;
      if (HANDED_ON.contains(to)) {
        edges(
            chart,
            owing(free, to),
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

  private static Set<TaskStatus> owing(Set<TaskStatus> free, TaskStatus to) {
    Set<TaskStatus> owing = EnumSet.copyOf(free);
    if (to != REVIEW_PENDING) {
      owing.retainAll(BEFORE_THE_CODE);
    }
    return owing;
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

  static void edges(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      Set<TaskStatus> from,
      String label,
      Class<? extends TaskMove> kind,
      Predicate<TaskMove> matches,
      TaskStatus to) {
    edges(chart, from, label, kind, matches, (_, _) -> true, to);
  }

  static void edges(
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

  static void edge(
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
