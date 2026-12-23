package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.TestStuckLogBuilder.stuckLog;
import static dev.jagt.orchestrator.job.reconcile.exhausted.TestExhaustedRowsBuilder.exhaustedRows;
import static dev.jagt.orchestrator.job.reconcile.usage.TestUsageEffectBuilder.usageEffect;
import static dev.jagt.orchestrator.job.usage.TestRateLimitEndingBuilder.rateLimitEnding;

import dev.jagt.orchestrator.job.StuckLog;
import dev.jagt.orchestrator.job.usage.RateLimitEnding;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import java.nio.file.Path;
import java.util.List;

public record TestReconcileEffectsBuilder(StateService state) {

  public static TestReconcileEffectsBuilder reconcileEffects(StateService state) {
    return new TestReconcileEffectsBuilder(state);
  }

  public ReconcileEffects build(List<StepEffect> effects, TaskStops stops) {
    return build(effects, stops, rateLimitEnding(state).build());
  }

  public ReconcileEffects build(List<StepEffect> effects, TaskStops stops, RateLimitEnding limit) {
    return build(effects, stops, limit, stuckLog(Path.of("/none")).build());
  }

  public ReconcileEffects build(
      List<StepEffect> effects, TaskStops stops, RateLimitEnding limit, StuckLog stuckLog) {
    return new ReconcileEffects(
        effects, stops, exhaustedRows(state).build(), usageEffect(limit).build(stops), stuckLog);
  }
}
