package dev.jagt.orchestrator.job.reconcile.usage;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.job.usage.RateLimitEnding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;

class UsageEffectTest {

  private final RateLimitEnding limit = mock(RateLimitEnding.class);
  private final BudgetEffect budget = mock(BudgetEffect.class);
  private final UsageEffect effect = new UsageEffect(limit, budget);

  @Test
  void overBudgetIsAskedOfTheBudgetForTheSameTaskAndItsState() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();

    effect.overBudget("ABC-42", task);

    verify(budget).overBudget("ABC-42", task);
  }

  @Test
  void endIfResetIsAskedOfTheRateLimitEndingForTheSameTask() {
    effect.endIfReset("ABC-42");

    verify(limit).endIfReset("ABC-42");
  }
}
