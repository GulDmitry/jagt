package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.CHECKS;
import static dev.jagt.orchestrator.flow.RegionIds.GIT;
import static dev.jagt.orchestrator.flow.RegionIds.PLAN;
import static dev.jagt.orchestrator.flow.RegionIds.REPO;
import static dev.jagt.orchestrator.flow.RegionIds.STOP;

import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.repo.GitPhase;
import dev.jagt.orchestrator.flow.repo.RepoPhase;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.statechart.RegionId;
import dev.jagt.statechart.StatechartBuilder;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Function;

/** The moves a task takes in place, whatever state its region stands in: each an internal edge. */
final class WrittenEdges {

  private WrittenEdges() {}

  static void declare(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    across(
        chart,
        STOP,
        EnumSet.allOf(StopKind.class),
        TaskMove.StopTriaged.class,
        "triaged",
        move -> new TaskEffect.Written.WritesStopRead(move.key(), move.read()));
    across(
        chart,
        PLAN,
        EnumSet.allOf(PlanGate.class),
        TaskMove.Told.class,
        "told",
        move -> new TaskEffect.Written.Tells(move.kind(), move.key()));
    across(
        chart,
        PLAN,
        EnumSet.allOf(PlanGate.class),
        TaskMove.ToldPoint.class,
        "told point",
        move -> new TaskEffect.Written.TellsPoint(move.pointId(), move.key()));
    across(
        chart,
        PLAN,
        EnumSet.allOf(PlanGate.class),
        TaskMove.Untold.class,
        "untold",
        move -> new TaskEffect.Written.Untells(move.kinds()));
    across(
        chart,
        CHECKS,
        EnumSet.allOf(ChecksPhase.class),
        TaskMove.ThreadsRead.class,
        "threads read",
        move -> new TaskEffect.Written.CountsThreads(move.unresolved()));
    across(
        chart,
        REPO,
        EnumSet.allOf(RepoPhase.class),
        TaskMove.HolderFirst.class,
        "holder first",
        _ -> new TaskEffect.Written.PutsHolderFirst());
    across(
        chart,
        GIT,
        EnumSet.complementOf(EnumSet.of(GitPhase.UNREAD)),
        TaskMove.TrustNarrowed.class,
        "trust narrowed",
        move -> new TaskEffect.Written.NarrowsTrust(move.entries()));
    chart
        .classes()
        .ignores(
            GIT,
            TaskMove.TrustNarrowed.class,
            EnumSet.of(GitPhase.UNREAD),
            "nothing was trusted yet, so no entry can leave it");
  }

  private static <S extends Enum<S>, M extends TaskMove> void across(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      RegionId<S> region,
      Set<S> states,
      Class<M> kind,
      String label,
      Function<M, TaskEffect> effect) {
    for (S from : states) {
      chart
          .transitions()
          .onMatching(region, from, kind, label, kind::isInstance)
          .emitFor(move -> effect.apply(kind.cast(move)))
          .internal();
    }
  }
}
