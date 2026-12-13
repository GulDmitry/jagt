package dev.jagt.orchestrator.task.usage;

import dev.jagt.orchestrator.task.FinishedTask;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** What a cost is of the weekly limit: the window's used % per USD jagt recorded inside it. */
public record WeeklyRate(double percentUsed, double spentUsd) {

  /** Empty where no recorded spend lies in the window, so no rate can be read. */
  public static Optional<WeeklyRate> over(
      double percentUsed, Instant windowStart, Instant now, List<FinishedTask> finished) {
    double spent =
        finished.stream()
            .filter(task -> task.spend().costUsd() != null)
            .filter(task -> task.finishedAt() >= windowStart.toEpochMilli())
            .filter(task -> task.finishedAt() <= now.toEpochMilli())
            .mapToDouble(task -> task.spend().costUsd())
            .sum();
    return spent > 0 ? Optional.of(new WeeklyRate(percentUsed, spent)) : Optional.empty();
  }

  public double shareOf(double costUsd) {
    return percentUsed / spentUsd * costUsd;
  }
}
