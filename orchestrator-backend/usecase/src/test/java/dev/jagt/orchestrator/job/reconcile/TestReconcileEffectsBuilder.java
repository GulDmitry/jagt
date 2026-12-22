package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.exhausted.TestExhaustedRowsBuilder.exhaustedRows;
import static dev.jagt.orchestrator.job.usage.TestRateLimitEndingBuilder.rateLimitEnding;

import dev.jagt.orchestrator.job.usage.RateLimitEnding;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import java.util.List;

public record TestReconcileEffectsBuilder(StateService state) {

  public static TestReconcileEffectsBuilder reconcileEffects(StateService state) {
    return new TestReconcileEffectsBuilder(state);
  }

  public ReconcileEffects build(List<StepEffect> effects, TaskStops stops) {
    return build(effects, stops, rateLimitEnding(state).build());
  }

  public ReconcileEffects build(List<StepEffect> effects, TaskStops stops, RateLimitEnding limit) {
    return new ReconcileEffects(effects, stops, exhaustedRows(state).build(), limit);
  }
}
