package dev.jagt.orchestrator.job.fault;

import java.util.List;

public record FaultCase(String name, long seed, List<FaultEvent> events, String pinned) {

  @Override
  public String toString() {
    return name
        + " (seed "
        + seed
        + ": "
        + String.join(", ", events.stream().map(FaultEvent::spelled).toList())
        + ")";
  }
}
