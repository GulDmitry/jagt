package dev.jagt.orchestrator.job.reconcile.usage;

import static dev.jagt.orchestrator.job.reconcile.usage.TestBudgetEffectBuilder.budgetEffect;

import dev.jagt.orchestrator.job.usage.RateLimitEnding;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.testing.FakeClock;

public record TestUsageEffectBuilder(RateLimitEnding limit) {

  public static TestUsageEffectBuilder usageEffect(RateLimitEnding limit) {
    return new TestUsageEffectBuilder(limit);
  }

  public UsageEffect build(TaskStops stops) {
    return new UsageEffect(limit, budgetEffect().build(stops, new FakeClock()));
  }
}
