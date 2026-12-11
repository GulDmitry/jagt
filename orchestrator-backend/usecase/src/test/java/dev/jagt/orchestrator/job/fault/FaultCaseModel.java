package dev.jagt.orchestrator.job.fault;

import java.util.List;

public record FaultCaseModel(String name, long seed, List<FaultEventModel> events, String pinned) {

  @Override
  public String toString() {
    return name
        + " (seed "
        + seed
        + ": "
        + String.join(", ", events.stream().map(FaultEventModel::spelled).toList())
        + ")";
  }
}
