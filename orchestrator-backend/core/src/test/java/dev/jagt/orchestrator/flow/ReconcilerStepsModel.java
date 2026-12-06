package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.CHECKS;
import static dev.jagt.orchestrator.flow.ChartRegions.LIFECYCLE;
import static dev.jagt.orchestrator.flow.ChartRegions.REQUEST;
import static dev.jagt.orchestrator.flow.ChartRegions.STOP;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.statechart.Fired;
import dev.jagt.statechart.Macrostep;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

final class ReconcilerStepsModel {

  private final TaskChart chart;

  ReconcilerStepsModel(TaskChart chart) {
    this.chart = chart;
  }

  ReconcilerWorldModel stepped(
      ReconcilerRunModel run,
      ReconcilerWorldModel at,
      TaskMove move,
      @Nullable ActionOrigin origin) {
    Macrostep<TaskEffect> step =
        chart
            .chart()
            .step(
                at.chart(),
                move instanceof TaskMove.Ticked ticked
                    ? ChartFacts.ticked(false, Map.of(), ticked)
                    : facts(at, origin),
                move);
    List<Fired> lifecycle =
        step.fired().stream().filter(fired -> fired.region().equals(LIFECYCLE.name())).toList();
    boolean moved = step.configuration().get(LIFECYCLE) != at.status();
    if (lifecycle.size() > 1 || (moved && lifecycle.size() != 1)) {
      run.violation(at, "S1 a status change is not one fired edge: " + lifecycle, move.toString());
    }
    return at.withChart(step.configuration());
  }

  boolean offered(ReconcilerWorldModel at, TaskAction action) {
    return chart
        .chart()
        .takes(LIFECYCLE, at.chart(), facts(at, ActionOrigin.BOARD), new TaskMove.Offers(action));
  }

  static boolean green(ReconcilerWorldModel at) {
    return at.chart().get(CHECKS) == ChecksPhase.READ && at.checks() == Pipeline.GREEN;
  }

  private ChartFacts facts(ReconcilerWorldModel at, @Nullable ActionOrigin origin) {
    Facts none = Facts.defaults();
    RequestPhase request = at.chart().get(REQUEST);
    StopKind stop = at.chart().get(STOP);
    Facts read =
        none.withDelivery(
                none.delivery()
                    .withHasReviewRequest(request != RequestPhase.NONE)
                    .withRequestMerged(request == RequestPhase.MERGED)
                    .withChecksGreen(green(at)))
            .withHold(
                none.hold()
                    .withStopped(stop != StopKind.NONE && stop != StopKind.PAUSE)
                    .withPaused(stop == StopKind.PAUSE))
            .withWorkspace(none.workspace().withSeveralRepos(true));
    return new ChartFacts(false, Map.of(), read, origin);
  }
}
