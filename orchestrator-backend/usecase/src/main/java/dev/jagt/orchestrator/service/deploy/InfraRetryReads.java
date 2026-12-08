package dev.jagt.orchestrator.service.deploy;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What the retries of a pipeline that died on infrastructure answer about a task. */
@Component
@RequiredArgsConstructor
public class InfraRetryReads {

  private final StateService stateService;
  private final TaskStops stops;
  private final InfraWaitProperties properties;
  private final Clock clock;

  /**
   * Whether the task's next step waits on the checks: elsewhere a pipeline dying on infrastructure
   * is nobody's wait.
   */
  public boolean applies(String taskId) {
    return stateService
        .task(taskId)
        .filter(task -> HandOverStatuses.waitsOnTheHost(task.standing().status()))
        .isPresent();
  }

  /**
   * The task is not stopped and its checks still read red, or it is live on the deploy branch,
   * whose own pipeline a retry was armed for.
   */
  public boolean stillWaiting(String taskId) {
    return stateService
        .task(taskId)
        .filter(task ->
            !task.work().stopped()
                && (StageStatuses.checkedWhereItLanded(task.standing().status())
                    || (HandOverStatuses.waitsOnTheHost(task.standing().status())
                        && Pipeline.of(task.checks().read()) == Pipeline.RED)))
        .isPresent();
  }

  /** The stop once the last wait is spent and the pipeline is red on infrastructure again. */
  public Optional<TaskStop> exhausted(String taskId) {
    return stops.trip(
        taskId,
        task ->
            InfraRetry.stop(
                task.checks().infraRetries(),
                task.round().trailOrNone(),
                properties.backoff().size(),
                clock.millis()));
  }

  /** The stop for a pipeline that could not be read or re-run, in the words of whatever refused. */
  public Optional<TaskStop> refused(String taskId, String words) {
    return stops.stop(taskId, TaskStop.Trigger.INFRA, words);
  }

  /**
   * What the armed retry waits on and when it goes, as a human reads it; blank where none is armed.
   */
  public String reading(String taskId) {
    return stateService
        .task(taskId)
        .flatMap(task -> InfraRetry.pending(task.checks().infraRetries()))
        .map(InfraRetry::reading)
        .orElse("");
  }
}
