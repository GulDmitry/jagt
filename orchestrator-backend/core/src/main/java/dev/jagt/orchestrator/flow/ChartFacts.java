package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * What the statechart's data are read from: the record's own facts that no region holds, who
 * pressed, whether a tick reads them whole, whether it found the checks red on the head, every
 * thread resolved and the deploy held by red pipelines alone. A projection presses nothing and
 * counts as human.
 */
record ChartFacts(
    boolean stampedAsk,
    Map<String, CheckerPhase> beneath,
    Facts facts,
    @Nullable ActionOrigin origin,
    boolean ticked,
    boolean redOnHead,
    boolean resolved,
    boolean redOnDeploy) {

  ChartFacts(
      boolean stampedAsk,
      Map<String, CheckerPhase> beneath,
      Facts facts,
      @Nullable ActionOrigin origin) {
    this(stampedAsk, beneath, facts, origin, false, false, false, false);
  }

  static final ActionOrigin PROJECTED = ActionOrigin.BOARD;

  static ChartFacts ticked(
      boolean stampedAsk, Map<String, CheckerPhase> beneath, TaskMove.Ticked ticked) {
    return new ChartFacts(
        stampedAsk,
        beneath,
        Facts.defaults()
            .withDelivery(
                Facts.Delivery.defaults()
                    .withChecksGreen(ticked.greenOnHead())
                    .withLiveDeploy(ticked.liveDeploy()))
            .withWorkspace(Facts.Workspace.defaults().withUnshipped(ticked.unshipped())),
        PROJECTED,
        true,
        ticked.redOnHead(),
        ticked.resolved(),
        ticked.redOnDeploy());
  }

  private static final Set<ActionOrigin> HUMAN = Set.of(ActionOrigin.BOARD, ActionOrigin.PALETTE);

  CheckerPhase beneath(String checker) {
    return beneath.getOrDefault(checker, CheckerPhase.NONE);
  }

  boolean human() {
    return human(origin);
  }

  static boolean human(@Nullable ActionOrigin by) {
    return by != null && HUMAN.contains(by);
  }
}
