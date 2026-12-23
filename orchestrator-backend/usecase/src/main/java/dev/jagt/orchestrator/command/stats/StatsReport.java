package dev.jagt.orchestrator.command.stats;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Clock;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StatsReport {

  private final StateService stateService;
  private final UsageStatsRenderer usage;
  private final CycleTimeRenderer cycleTimes;
  private final DeliveryRenderer delivery;
  private final Clock clock;

  /**
   * One read for both sections: a task retired between them would leave the halves describing
   * different sets.
   */
  public String render() {
    Map<String, TaskState> tasks = stateService.tasks();
    return usage.render(tasks)
        + "\n"
        + cycleTimes.render(tasks, clock.millis())
        + "\n"
        + delivery.render();
  }
}
