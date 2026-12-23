package dev.jagt.orchestrator.task.usage;

import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.stop.TaskStop.Trigger;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/**
 * How fast finished work reached each stage, and how often a round of review was the last one. A
 * task that never stood in a stage is left out of that stage's times.
 */
public record DeliveryFigures(
    Map<DeliveryStage, List<Long>> sortedTimes,
    int approved,
    int approvedOnce,
    int deployedRounds,
    int rounds,
    Map<Trigger, Integer> stops) {

  public DeliveryFigures {
    sortedTimes = Map.copyOf(sortedTimes);
    stops = Map.copyOf(stops);
  }

  public static DeliveryFigures over(List<FinishedTask> finished) {
    Map<DeliveryStage, List<Long>> times = new EnumMap<>(DeliveryStage.class);
    for (DeliveryStage stage : DeliveryStage.values()) {
      times.put(
          stage,
          finished.stream()
              .map(stage::elapsed)
              .filter(OptionalLong::isPresent)
              .map(OptionalLong::getAsLong)
              .sorted()
              .toList());
    }
    List<FinishedTask> approved =
        finished.stream().filter(task -> DeliveryStage.APPROVED.elapsed(task).isPresent()).toList();
    List<FinishedTask> sent = finished.stream().filter(task -> task.course().rounds() > 0).toList();
    Map<Trigger, Integer> stops = new EnumMap<>(Trigger.class);
    finished.forEach(task ->
        task.course()
            .stops()
            .forEach((trigger, count) -> stops.merge(trigger, count, Integer::sum)));
    return new DeliveryFigures(
        times,
        approved.size(),
        (int) approved.stream().filter(task -> task.course().rounds() == 1).count(),
        (int)
            sent.stream().filter(task -> DeliveryStage.DEPLOYED.elapsed(task).isPresent()).count(),
        sent.stream().mapToInt(task -> task.course().rounds()).sum(),
        stops);
  }

  public int count(DeliveryStage stage) {
    return times(stage).size();
  }

  public long median(DeliveryStage stage) {
    List<Long> times = times(stage);
    return (times.get((times.size() - 1) / 2) + times.get(times.size() / 2)) / 2;
  }

  /** Nearest rank. */
  public long p85(DeliveryStage stage) {
    List<Long> times = times(stage);
    return times.get((int) Math.ceil(times.size() * 0.85) - 1);
  }

  /** Most frequent first; equal counts in the order the reasons are declared. */
  public List<Map.Entry<Trigger, Integer>> stopsByCount() {
    List<Map.Entry<Trigger, Integer>> ranked = new ArrayList<>(stops.entrySet());
    ranked.sort(
        Map.Entry.<Trigger, Integer>comparingByValue()
            .reversed()
            .thenComparing(Map.Entry.comparingByKey()));
    return ranked;
  }

  private List<Long> times(DeliveryStage stage) {
    return sortedTimes.getOrDefault(stage, List.of());
  }
}
