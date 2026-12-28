package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class ChartSurroundingsModel {

  private final TaskChart chart;

  ChartSurroundingsModel(TaskChart chart) {
    this.chart = chart;
  }

  List<ChartFacts> surroundings() {
    List<ChartFacts> facts = new ArrayList<>();
    for (boolean stamped : List.of(false, true)) {
      facts.add(around(stamped, CheckerPhase.NONE));
    }
    facts.add(around(false, CheckerPhase.ROUND_OPEN));
    facts.add(around(false, CheckerPhase.PASSED));
    facts.add(
        new ChartFacts(
            false,
            Map.of(),
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withChecksGreen(true)),
            ActionOrigin.BOARD,
            true,
            false,
            true,
            false));
    facts.add(
        new ChartFacts(
            false, Map.of(), Facts.defaults(), ActionOrigin.BOARD, true, true, true, false));
    facts.add(
        new ChartFacts(
            false, Map.of(), Facts.defaults(), ActionOrigin.BOARD, true, false, false, true));
    facts.add(
        new ChartFacts(
            false,
            Map.of(),
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withLiveDeploy(true)),
            ActionOrigin.BOARD,
            true,
            false,
            false,
            false));
    return facts;
  }

  ChartFacts around(boolean stamped, CheckerPhase beneath) {
    Map<String, CheckerPhase> under = new HashMap<>();
    chart.composition().checkers().forEach(id -> under.put(id, beneath));
    return new ChartFacts(stamped, under, Facts.defaults(), ActionOrigin.BOARD);
  }

  static List<ChartFacts> offered() {
    Facts none = Facts.defaults();
    Facts every =
        new Facts(
            new Facts.Delivery(true, true, true, true, true, true, true, () -> true),
            new Facts.Hold(true, true, true, true, true, () -> true),
            new Facts.Workspace(true, true, true, false, false, Optional::empty, Optional::empty),
            new Facts.Reach(true, true, false, false, null, null, Facts.Host.defaults()),
            new Facts.Posts(true));
    List<Facts> variants =
        List.of(
            none,
            every,
            none.withDelivery(none.delivery().withHasReviewRequest(true)),
            none.withDelivery(none.delivery().withRequestMerged(true)),
            none.withDelivery(none.delivery().withLiveDeploy(true)),
            none.withDelivery(none.delivery().withRevertConflict(true)),
            none.withDelivery(none.delivery().withShippedNoRequest(true)),
            none.withDelivery(none.delivery().withHasReviewRequest(true).withChecksGreen(true)),
            none.withDelivery(none.delivery().withMergedNow(() -> true)),
            none.withHold(none.hold().withDeployWithheld(true)),
            none.withHold(none.hold().withStopped(true)),
            none.withHold(none.hold().withPlanClosed(true)),
            none.withHold(none.hold().withAgentLive(() -> true)),
            none.withWorkspace(none.workspace().withGitStateChanged(true)),
            none.withWorkspace(none.workspace().withRepoRequested(true)),
            none.withWorkspace(none.workspace().withSeveralRepos(true)),
            new Facts(
                none.delivery(),
                none.hold(),
                none.workspace(),
                none.reach(),
                new Facts.Posts(true)),
            none.withReach(none.reach().withScenarios(true)),
            none.withReach(none.reach().withShellEscape(true)));
    return variants.stream()
        .map(facts -> new ChartFacts(false, Map.of(), facts, ActionOrigin.BOARD))
        .toList();
  }
}
