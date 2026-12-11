package dev.jagt.orchestrator.job.fault;

import java.util.List;
import java.util.stream.Stream;

/**
 * An ending other than {@code deploys} that a schedule holding every one of {@code faults} may
 * reach: one the flow intends, or a known defect's, named by the task that fixes it.
 */
public record FaultEnding(List<FaultEvent> faults, String ending, String fixedBy) {

  public static List<String> endings(List<FaultEnding> rows, List<FaultEvent> schedule) {
    return Stream.concat(
            Stream.of("deploys"),
            rows.stream()
                .filter(row -> schedule.containsAll(row.faults()))
                .map(FaultEnding::ending))
        .distinct()
        .toList();
  }

  @Override
  public String toString() {
    return String.join(", ", faults.stream().map(FaultEvent::spelled).toList())
        + " -> "
        + ending
        + " ("
        + fixedBy
        + ")";
  }
}
