package dev.jagt.orchestrator.command.stats;

import static dev.jagt.orchestrator.command.TestFinishedTaskBuilder.finishedTask;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.service.usage.UsageLedger;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.usage.CostPerAcceptedTask;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UsageStatsCostPerAcceptedTest {

  private static final long NOW = 1_000_000_000L;

  @TempDir private Path root;
  private final FinishedTasks finished = mock(FinishedTasks.class);
  private StateService state;
  private UsageTracker tracker;
  private UsageStatsRenderer renderer;

  @BeforeEach
  void rendererReadsTheTrackerAndNoLimitsWereRead() {
    state = stateService().withRoot(root).build();
    tracker = new UsageTracker(state, mock(UsageLedger.class));
    renderer =
        new UsageStatsRenderer(
            tracker,
            new UsageLimits(Optional.empty()),
            finished,
            Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC));
  }

  @Test
  void statsEndsWithTheLastSevenDaysCostPerAcceptedTaskAsLowerBoundWhereSpendIsUnknown() {
    var shipped =
        finishedTask()
            .withFinishedAt(NOW)
            .withSpend(new FinishedTask.Spend(0, 4.0, null, null))
            .build();
    var unread =
        finishedTask().withId("ABC-2").withFinishedAt(NOW - 1).withStatus(TaskStatus.NEW).build();
    when(finished.all()).thenReturn(List.of(shipped, unread));

    String out = renderer.render(state.tasks());

    assertThat(out)
        .contains("cost per accepted task, last 7 days: ≥ 4.00 USD (1 shipped of 2 finished)\n");
  }

  @Test
  void saysUnknownWhereNothingShippedInTheLastSevenDays() {
    assertThat(UsageStatsRenderer.costPerAccepted(new CostPerAcceptedTask(0, 3, 2.0, false)))
        .isEqualTo("cost per accepted task, last 7 days: unknown (0 shipped of 3 finished)\n");
  }

  @Test
  void doesNotMarkLowerBoundWhereEverySpendIsKnown() {
    assertThat(UsageStatsRenderer.costPerAccepted(new CostPerAcceptedTask(2, 3, 9.0, false)))
        .isEqualTo("cost per accepted task, last 7 days: 4.50 USD (2 shipped of 3 finished)\n");
  }

  @Test
  void takesTheMedianCostOfDeployedTasksAndLeavesOutOneWithAnUnreadSpend() {
    List<FinishedTask> finished =
        List.of(
            finishedTask()
                .withId("ABC-1")
                .withSpend(new FinishedTask.Spend(0, 1.0, null, null))
                .build(),
            finishedTask()
                .withId("ABC-2")
                .withSpend(new FinishedTask.Spend(0, 4.0, null, null))
                .build(),
            finishedTask().withId("ABC-3").build(),
            finishedTask()
                .withId("ABC-4")
                .withSpend(new FinishedTask.Spend(0, 90.0, null, null))
                .withStatus(TaskStatus.CI_POLLING)
                .build());

    assertThat(UsageStatsRenderer.costPerDeployed(finished))
        .isEqualTo(
            "median cost per deployed task: 2.50 USD (2 of 3 deployed with a known spend)\n");
  }

  @Test
  void saysUnknownWhenNoDeployedTaskHasKnownSpend() {
    List<FinishedTask> finished = List.of(finishedTask().build());

    assertThat(UsageStatsRenderer.costPerDeployed(finished))
        .isEqualTo(
            "median cost per deployed task: unknown (1 deployed, none with a known spend)\n");
  }

  @Test
  void marksTheMedianCostAsLowerBoundWhenDeployedTaskHadAnUnpricedCall() {
    List<FinishedTask> finished =
        List.of(
            finishedTask()
                .withSpend(
                    new FinishedTask.Spend(
                        0,
                        2.0,
                        null,
                        TokenUsage.ofCall(10, 0, 10, 2.0)
                            .plus(TokenUsage.ofUnpricedCall(10, 0, 10))))
                .build());

    assertThat(UsageStatsRenderer.costPerDeployed(finished))
        .isEqualTo(
            "median cost per deployed task: ≥ 2.00 USD (1 of 1 deployed with a known spend)\n");
  }

  @Test
  void marksTasksUsdAsLowerBoundWhenItHadAnUnpricedCall() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.CI_POLLING).build());
    tracker.chargeTask(
        "ABC-1",
        TokenUsage.ofCall(25_000, 0, 100, 0.05).plus(TokenUsage.ofUnpricedCall(10, 0, 10)));

    String out = renderer.render(state.tasks());

    assertThat(out.lines().filter(l -> l.startsWith("ABC-1")).findFirst().orElseThrow())
        .contains("≥0.05");
  }
}
