package dev.jagt.orchestrator.job.reconcile.usage;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Stops a task that passed a limit of {@code usageLimits.perTask}, naming spent and limit. */
@Service
@RequiredArgsConstructor
public class BudgetEffect {

  private final UsageLimitsProperties properties;
  private final TaskStops stops;
  private final Clock clock;

  public void overBudget(String taskId, TaskState task) {
    if (task.standing().status().landed()) {
      return;
    }
    TokenUsage spent = task.gate().totalUsage();
    properties
        .perTask()
        .breach(spent.total(), spent.costUsd(), tookSoFar(task.standing().history()))
        .ifPresent(evidence -> stops.stop(taskId, TaskStop.Trigger.BUDGET, evidence));
  }

  private Duration tookSoFar(List<StatusChange> history) {
    return history.isEmpty()
        ? Duration.ZERO
        : Duration.ofMillis(clock.millis() - history.get(0).at());
  }
}
