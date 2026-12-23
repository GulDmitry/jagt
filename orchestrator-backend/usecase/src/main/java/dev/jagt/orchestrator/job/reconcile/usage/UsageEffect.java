package dev.jagt.orchestrator.job.reconcile.usage;

import dev.jagt.orchestrator.job.usage.RateLimitEnding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What the usage limits say of a task: its stop, its end and its budget. */
@Service
@RequiredArgsConstructor
public class UsageEffect {

  private final RateLimitEnding limit;
  private final BudgetEffect budget;

  public TaskStop named(String taskId, TaskStop earned) {
    return limit.named(taskId, earned);
  }

  public void endIfReset(String taskId) {
    limit.endIfReset(taskId);
  }

  public void overBudget(String taskId, TaskState task) {
    budget.overBudget(taskId, task);
  }
}
