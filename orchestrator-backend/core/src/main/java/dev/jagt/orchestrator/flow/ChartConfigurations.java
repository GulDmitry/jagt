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

import dev.jagt.statechart.Configuration;
import dev.jagt.statechart.Statechart;
import java.util.HashMap;
import java.util.Map;

/** The configuration a task's phases stand in, for the regions the chart declares. */
final class ChartConfigurations {

  private ChartConfigurations() {}

  static Configuration configurationOf(
      Statechart<TaskMove, ChartFacts, TaskEffect> chart, Composition composition, Phases phases) {
    Map<String, String> plain = new HashMap<>(corePhases(phases));
    composition.checkers().forEach(id -> plain.put(id, phases.checker(id).name()));
    return chart.configuration(plain);
  }

  private static Map<String, String> corePhases(Phases phases) {
    return Map.ofEntries(
        Map.entry(LIFECYCLE.name(), phases.progress().lifecycle().name()),
        Map.entry(STOP.name(), phases.progress().stop().name()),
        Map.entry(PLAN.name(), phases.progress().plan().name()),
        Map.entry(REPORT.name(), phases.progress().report().name()),
        Map.entry(TURN.name(), phases.progress().turn().name()),
        Map.entry(DEPLOY.name(), phases.delivery().deploy().name()),
        Map.entry(SESSION.name(), phases.progress().session().name()),
        Map.entry(GIT.name(), phases.delivery().git().name()),
        Map.entry(REPO.name(), phases.delivery().repo().name()),
        Map.entry(REQUEST.name(), phases.delivery().request().name()),
        Map.entry(CHECKS.name(), phases.gates().checks().name()),
        Map.entry(APPROVAL.name(), phases.gates().approval().name()),
        Map.entry(INFRA.name(), phases.gates().infra().name()),
        Map.entry(MasterRegion.REGION.name(), phases.watchers().master().name()));
  }
}
