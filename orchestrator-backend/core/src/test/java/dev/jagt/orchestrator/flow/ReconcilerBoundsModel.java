package dev.jagt.orchestrator.flow;

import java.time.Duration;

final class ReconcilerBoundsModel {

  static final Duration BEAT = Duration.ofMinutes(1);
  static final int SHOWN = 5;

  private ReconcilerBoundsModel() {}

  static int bound() {
    return ProgressStep.ALL.stream()
        .map(step -> StepPolicy.of(step, Reconciler.Budgets.uniform(BEAT)))
        .mapToInt(row -> row.retries() + row.restarts() + 1)
        .sum();
  }
}
