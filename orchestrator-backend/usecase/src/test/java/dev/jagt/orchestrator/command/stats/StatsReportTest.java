package dev.jagt.orchestrator.command.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StatsReportTest {

  private final StateService stateService = mock(StateService.class);
  private final UsageStatsRenderer usage = mock(UsageStatsRenderer.class);
  private final CycleTimeRenderer cycleTimes = mock(CycleTimeRenderer.class);
  private final DeliveryRenderer delivery = mock(DeliveryRenderer.class);

  @Test
  void joinsTheSpendTheCycleTimeAndTheDeliveryIntoOneReport() {
    Map<String, TaskState> tasks = Map.of();
    when(stateService.tasks()).thenReturn(tasks);
    when(usage.render(tasks)).thenReturn("spend");
    when(cycleTimes.render(tasks, 2_000_000L)).thenReturn("cycle");
    when(delivery.render()).thenReturn("delivery");
    Clock asked = new FakeClock(Instant.ofEpochMilli(2_000_000L));

    String report = new StatsReport(stateService, usage, cycleTimes, delivery, asked).render();

    assertThat(report).isEqualTo("spend\ncycle\ndelivery");
  }
}
