package dev.jagt.orchestrator.service.reach;

import dev.jagt.orchestrator.flow.InvariantBreak;
import dev.jagt.orchestrator.flow.Unclassified;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * What the reducer finds wrong with jagt's own chart is logged and the board's head says so until a
 * restart: a move with no class, a write that broke an invariant.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReducerFaults {

  private final Reach reach;

  public void unclassified(Unclassified found) {
    String where = String.join(" ", found.where());
    log.atWarn()
        .setMessage("move unclassified")
        .addKeyValue("kind", found.kind())
        .addKeyValue("where", where)
        .addKeyValue("refused", found.refused())
        .addKeyValue("effect", "the board's head says so, a claim or a press is refused")
        .log();
    reach.marked(
        new ReachLost(
            "flow", found.kind(), List.of(), "the chart declares no class for it at " + where));
  }

  public void violated(InvariantBreak found) {
    log.atError()
        .setMessage("reducer invariant broken")
        .addKeyValue("key", found.invariant())
        .addKeyValue("kind", found.move())
        .addKeyValue("alias", found.alias())
        .addKeyValue("cause", found.said())
        .addKeyValue("effect", "the write stands and the board's head says so")
        .log();
    reach.marked(
        new ReachLost("flow", found.invariant() + " " + found.move(), List.of(), found.said()));
  }
}
