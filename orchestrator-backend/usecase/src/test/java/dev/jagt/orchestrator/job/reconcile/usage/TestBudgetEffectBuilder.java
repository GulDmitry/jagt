package dev.jagt.orchestrator.job.reconcile.usage;

import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import java.nio.file.Path;
import java.time.Clock;
import lombok.With;

@With
public record TestBudgetEffectBuilder(Path root, UsageLimitsProperties.PerTask perTask) {

  public static TestBudgetEffectBuilder budgetEffect() {
    return new TestBudgetEffectBuilder(Path.of("/state"), UsageLimitsProperties.PerTask.unset());
  }

  public BudgetEffect build(StateService state, Clock clock) {
    return build(taskStops().withRoot(root).build(state, clock), clock);
  }

  public BudgetEffect build(TaskStops stops, Clock clock) {
    UsageLimitsProperties shipped = UsageLimitsProperties.defaults();
    UsageLimitsProperties limits =
        new UsageLimitsProperties(
            shipped.enabled(),
            shipped.every(),
            shipped.thresholds(),
            shipped.paidThresholds(),
            shipped.wakeOnReset(),
            perTask);
    return new BudgetEffect(limits, stops, clock);
  }
}
