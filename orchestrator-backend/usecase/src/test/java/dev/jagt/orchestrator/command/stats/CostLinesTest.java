package dev.jagt.orchestrator.command.stats;

import static dev.jagt.orchestrator.command.TestFinishedTaskBuilder.finishedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CostLinesTest {

  private static final Instant NOW = Instant.parse("2026-12-10T12:00:00Z");
  private static final Instant IN_WINDOW = NOW.minus(Duration.ofDays(1));
  private static final SubscriptionUsage.Window WEEK_AT_40 =
      new SubscriptionUsage.Window("week", 40.0, Optional.of(NOW.plus(Duration.ofDays(3))));

  private final FinishedTasks finished = mock(FinishedTasks.class);
  private final Clock clock = new FakeClock(NOW);

  @Test
  void showsMedianAndNinetiethPercentileAsShareOfTheWeekWhereTheWindowAndItsSpendAreRead() {
    FinishedTask ten =
        finishedTask()
            .withId("ABC-1")
            .withFinishedAt(IN_WINDOW.toEpochMilli())
            .withSpend(new FinishedTask.Spend(0, 10.0, null, null))
            .build();
    FinishedTask thirty =
        finishedTask()
            .withId("ABC-2")
            .withFinishedAt(IN_WINDOW.toEpochMilli())
            .withSpend(new FinishedTask.Spend(0, 30.0, null, null))
            .build();
    FinishedTask notDeployed =
        finishedTask()
            .withId("ABC-3")
            .withStatus(TaskStatus.NEW)
            .withFinishedAt(IN_WINDOW.toEpochMilli())
            .withSpend(new FinishedTask.Spend(0, 160.0, null, null))
            .build();
    when(finished.all()).thenReturn(List.of(ten, thirty, notDeployed));
    UsageLimits limits =
        new UsageLimits(
            Optional.of(() ->
                new SubscriptionUsage.Read(
                    new SubscriptionUsage.Snapshot(List.of(WEEK_AT_40), Optional.empty()))));
    limits.refresh(NOW);

    String out = new CostLines(finished, limits, clock).render();

    assertThat(out)
        .contains(
            "cost per deployed task: median 20.00 USD (4.0 % of a week),"
                + " p90 30.00 USD (6.0 % of a week) (2 of 2 deployed with a known spend)\n");
  }

  @Test
  void leavesTheShareUnknownAndKeepsTheUsdWhereTheWeeklyWindowIsUnread() {
    FinishedTask deployed =
        finishedTask().withSpend(new FinishedTask.Spend(0, 12.5, null, null)).build();
    when(finished.all()).thenReturn(List.of(deployed));
    UsageLimits limits =
        new UsageLimits(Optional.of(() -> new SubscriptionUsage.Unreadable("expired")));
    limits.refresh(NOW);

    String out = new CostLines(finished, limits, clock).render();

    assertThat(out)
        .contains(
            "median 12.50 USD (share of a week unknown), p90 12.50 USD (share of a week unknown)");
  }

  @Test
  void leavesTheShareUnknownWhereNoSpendWasRecordedInTheWindow() {
    FinishedTask old =
        finishedTask()
            .withId("ABC-1")
            .withFinishedAt(NOW.minus(Duration.ofDays(20)).toEpochMilli())
            .withSpend(new FinishedTask.Spend(0, 10.0, null, null))
            .build();
    when(finished.all()).thenReturn(List.of(old));
    UsageLimits limits =
        new UsageLimits(
            Optional.of(() ->
                new SubscriptionUsage.Read(
                    new SubscriptionUsage.Snapshot(List.of(WEEK_AT_40), Optional.empty()))));
    limits.refresh(NOW);

    String out = new CostLines(finished, limits, clock).render();

    assertThat(out).contains("median 10.00 USD (share of a week unknown)");
  }
}
