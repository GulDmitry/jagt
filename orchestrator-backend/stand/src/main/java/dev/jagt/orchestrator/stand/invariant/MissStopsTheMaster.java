package dev.jagt.orchestrator.stand.invariant;

import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.List;
import java.util.stream.Stream;

public final class MissStopsTheMaster implements Invariant {

  public static final String NAME = "miss-stops-the-master";

  @Override
  public List<Violation> check(RunRecord run) {
    return run.misses().stream().flatMap(miss -> masterMovesAfter(run, miss)).toList();
  }

  private static Stream<Violation> masterMovesAfter(RunRecord run, RunRecord.Miss miss) {
    return run.history(miss.task()).stream()
        .filter(step ->
            step.at().isAfter(miss.at()) && step.origin().equals(ActionOrigin.MASTER.name()))
        .map(step ->
            new Violation(
                NAME,
                step.at(),
                miss.task()
                    + " moved to "
                    + step.status()
                    + " by MASTER after the miss "
                    + miss.line()));
  }
}
