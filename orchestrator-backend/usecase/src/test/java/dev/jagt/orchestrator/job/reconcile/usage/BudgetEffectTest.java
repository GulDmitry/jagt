package dev.jagt.orchestrator.job.reconcile.usage;

import static dev.jagt.orchestrator.job.reconcile.usage.TestBudgetEffectBuilder.budgetEffect;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.UsageLimitsProperties.PerTask;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import dev.jagt.orchestrator.task.usage.Metered;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BudgetEffectTest {

  private final FakeClock clock = new FakeClock();
  private final Instant now = clock.instant();

  @TempDir private Path root;

  @Test
  void stopsTheTaskAsBudgetNamingTokensSpentAndLimitWhereTokensPassTheirLimit() {
    StateService state = stateService().withRoot(root).build();
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .gate(gb ->
                gb.metered(new Metered(new TokenUsage(1, 1_000_000, 100_000, 100_000, 1.0), null)))
            .build();
    state.putTask("ABC-42", task);

    budgetEffect()
        .withRoot(root)
        .withPerTask(new PerTask(1_000_000L, null, null))
        .build(state, clock)
        .overBudget("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().work().stop())
        .isNotNull()
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(TaskStop.Trigger.BUDGET, "tokens: 1200000 spent, limit 1000000");
  }

  @Test
  void countsTheAgentSessionAndJagtsOwnReadsTogetherAgainstTheCostLimit() {
    StateService state = stateService().withRoot(root).build();
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .gate(gb ->
                gb.metered(
                    new Metered(
                        new TokenUsage(1, 10, 0, 10, 3.0),
                        new AgentSpend(new TokenUsage(1, 10, 0, 10, 3.0), Map.of()))))
            .build();
    state.putTask("ABC-42", task);

    budgetEffect()
        .withRoot(root)
        .withPerTask(new PerTask(null, 5.0, null))
        .build(state, clock)
        .overBudget("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().work().stop())
        .isNotNull()
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(TaskStop.Trigger.BUDGET, "cost: 6.00 USD spent, limit 5.00 USD");
  }

  @Test
  void runsTheWallClockFromTheTasksFirstRecordedStep() {
    StateService state = stateService().withRoot(root).build();
    StatusChange first =
        new StatusChange(
            TaskStatus.IN_PROGRESS, now.minus(Duration.ofMinutes(190)).toEpochMilli(), null);
    StatusChange second =
        new StatusChange(
            TaskStatus.CI_POLLING, now.minus(Duration.ofMinutes(5)).toEpochMilli(), null);
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .standing(sb -> sb.history(List.of(first, second)))
            .build();
    state.putTask("ABC-42", task);

    budgetEffect()
        .withRoot(root)
        .withPerTask(new PerTask(null, null, Duration.ofHours(3)))
        .build(state, clock)
        .overBudget("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().work().stop())
        .isNotNull()
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(TaskStop.Trigger.BUDGET, "wall clock: 190 min spent, limit 180 min");
  }

  @Test
  void stopsNothingWhereNoLimitIsSet() {
    StateService state = stateService().withRoot(root).build();
    StatusChange first =
        new StatusChange(
            TaskStatus.IN_PROGRESS, now.minus(Duration.ofDays(30)).toEpochMilli(), null);
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.history(List.of(first)))
            .gate(
                gb -> gb.metered(new Metered(new TokenUsage(1, 900_000_000, 0, 0, 9_000.0), null)))
            .build();
    state.putTask("ABC-42", task);

    budgetEffect().withRoot(root).build(state, clock).overBudget("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
  }

  @Test
  void leavesDeployedTaskAloneThoughItPassedLimit() {
    StateService state = stateService().withRoot(root).build();
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .gate(gb -> gb.metered(new Metered(new TokenUsage(1, 2_000_000, 0, 0, 1.0), null)))
            .build();
    state.putTask("ABC-42", task);

    budgetEffect()
        .withRoot(root)
        .withPerTask(new PerTask(1_000_000L, null, null))
        .build(state, clock)
        .overBudget("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
  }
}
