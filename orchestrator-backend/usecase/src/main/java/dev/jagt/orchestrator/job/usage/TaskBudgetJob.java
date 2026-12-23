package dev.jagt.orchestrator.job.usage;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.time.Clock;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Stops a task that passed a limit of {@code usageLimits.perTask}, naming spent and limit. */
@Service
@RequiredArgsConstructor
public class TaskBudgetJob implements TaskJob {

  private static final Set<TaskStatus> FINISHED =
      EnumSet.of(TaskStatus.DEPLOYED, TaskStatus.REVERTED, TaskStatus.DONE);

  private final UsageLimitsProperties properties;
  private final TaskStops stops;
  private final Clock clock;

  @Override
  public String id() {
    return "budget";
  }

  @Override
  public String describe() {
    return "stop a task that passed its token, cost or wall-clock limit";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public Watch watch() {
    return Watch.defaults().withStatuses(status -> !FINISHED.contains(status));
  }

  @Override
  public void run(String taskId, TaskState task) {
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
