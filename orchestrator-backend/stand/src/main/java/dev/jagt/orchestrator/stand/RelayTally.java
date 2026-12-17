package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.stand.invariant.TimelineFile;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class RelayTally {

  private final TimelineLog log;
  private final Set<String> stepsRelayed = new HashSet<>();
  private int relaysSeen;

  RelayTally(TimelineLog log) {
    this.log = log;
  }

  public boolean relayed(String step) {
    return stepsRelayed.contains(step);
  }

  void relayed(String id, List<String> steps) {
    if (steps.isEmpty()) {
      log.note("context of " + id + " changed, no brief step recognised");
      return;
    }
    relaysSeen++;
    stepsRelayed.addAll(steps);
    log.note(TimelineFile.relayLine(id, steps));
  }

  public int relaysSeen() {
    return relaysSeen;
  }
}
