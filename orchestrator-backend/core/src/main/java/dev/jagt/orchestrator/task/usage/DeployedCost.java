package dev.jagt.orchestrator.task.usage;

import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Objects;

/**
 * The cost of the tasks that reached DEPLOYED; one whose session spend was never read is left out,
 * not counted as 0.
 */
public record DeployedCost(int deployed, List<Double> sortedCosts, boolean lowerBound) {

  public DeployedCost {
    sortedCosts = List.copyOf(sortedCosts);
  }

  public static DeployedCost over(List<FinishedTask> finished) {
    List<FinishedTask> deployed =
        finished.stream().filter(task -> task.reached(TaskStatus.DEPLOYED)).toList();
    return new DeployedCost(
        deployed.size(),
        deployed.stream()
            .map(task -> task.spend().costUsd())
            .filter(Objects::nonNull)
            .sorted()
            .toList(),
        deployed.stream().anyMatch(task -> task.spend().costIsLowerBound()));
  }

  public int known() {
    return sortedCosts.size();
  }

  public double median() {
    return (sortedCosts.get((known() - 1) / 2) + sortedCosts.get(known() / 2)) / 2;
  }

  /** Nearest rank. */
  public double p90() {
    return sortedCosts.get((int) Math.ceil(known() * 0.9) - 1);
  }
}
