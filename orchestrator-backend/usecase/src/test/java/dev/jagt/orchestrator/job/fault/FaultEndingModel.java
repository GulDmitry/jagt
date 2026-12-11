package dev.jagt.orchestrator.job.fault;

import java.util.List;
import java.util.stream.Stream;

/**
 * An ending other than {@code deploys} that a schedule holding every one of {@code faults} may
 * reach: one the flow intends, or a known defect's, named by the task that fixes it.
 */
public record FaultEndingModel(List<FaultEventModel> faults, String ending, String fixedBy) {

  public static List<String> endings(List<FaultEndingModel> rows, List<FaultEventModel> schedule) {
    return Stream.concat(
            Stream.of("deploys"),
            rows.stream()
                .filter(row -> schedule.containsAll(row.faults()))
                .map(FaultEndingModel::ending))
        .distinct()
        .toList();
  }

  @Override
  public String toString() {
    return String.join(", ", faults.stream().map(FaultEventModel::spelled).toList())
        + " -> "
        + ending
        + " ("
        + fixedBy
        + ")";
  }
}
