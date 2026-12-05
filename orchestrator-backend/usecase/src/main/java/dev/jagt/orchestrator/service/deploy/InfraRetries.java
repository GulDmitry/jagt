package dev.jagt.orchestrator.service.deploy;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The re-runs of a pipeline that died on infrastructure, kept on the task so they outlive a
 * restart: the ones sent since the last lift, and at most one armed. Only the host's own verdict
 * arms one, and only the job sends it.
 */
@Component
@RequiredArgsConstructor
public class InfraRetries {

  private final StateService stateService;
  private final TaskStops stops;
  private final InfraWaitProperties properties;
  private final Clock clock;

  /**
   * The retry waiting for {@code pipelineUrl}: the one already armed, or a new one; empty once
   * every wait was spent.
   */
  public Optional<InfraRetry> arm(
      String taskId, String project, String pipelineUrl, String jobs, String reason) {
    AtomicReference<Optional<InfraRetry>> armed = new AtomicReference<>(Optional.empty());
    stateService.reduce(
        taskId, (reducer, task) -> armOn(reducer, task, project, pipelineUrl, jobs, reason, armed));
    return armed.get();
  }

  private TaskState armOn(
      TaskReducer reducer,
      TaskState task,
      String project,
      String pipelineUrl,
      String jobs,
      String reason,
      AtomicReference<Optional<InfraRetry>> armed) {
    Optional<InfraRetry> pending =
        InfraRetry.pending(task.checks().infraRetries())
            .filter(retry -> retry.pipelineUrl().equals(pipelineUrl));
    if (pending.isPresent()) {
      armed.set(pending);
      return task;
    }
    List<InfraRetry> sent =
        InfraRetry.sentSince(task.checks().infraRetries(), task.round().trailOrNone());
    Optional<InfraRetry> next =
        properties
            .before(sent.size())
            .map(wait ->
                InfraRetry.armed(
                    clock.millis() + wait.toMillis(),
                    project,
                    pipelineUrl,
                    jobs,
                    reason,
                    sent.size() + 1,
                    properties.backoff().size()));
    armed.set(next);
    return next.map(retry -> reducer.infraArmed(task, retry)).orElse(task);
  }

  /** Forgets the armed retry; the sent ones stay counted. */
  public void clearArmed(String taskId) {
    stateService.reduce(taskId, (reducer, task) -> reducer.infraCleared(task, false));
  }

  /**
   * Forgets the armed retry and the sent ones: a run that went green or red for the code owes no
   * more.
   */
  public void clearAll(String taskId) {
    stateService.reduce(taskId, (reducer, task) -> reducer.infraCleared(task, true));
  }

  /** The retry sent: it joins those counted, and the task's history keeps the move. */
  public void sent(String taskId, InfraRetry retry) {
    long now = clock.millis();
    stateService.reduce(
        taskId, (reducer, task) -> reducer.infraSent(task, retry, now).withMoveRecorded(now));
  }

  /** The armed retries whose time has come, by task. */
  public Map<String, InfraRetry> due() {
    long now = clock.millis();
    Map<String, InfraRetry> due = new LinkedHashMap<>();
    stateService.tasks().entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .forEach(task ->
            InfraRetry.pending(task.getValue().checks().infraRetries())
                .filter(retry -> retry.at() <= now)
                .ifPresent(retry -> due.put(task.getKey(), retry)));
    return due;
  }

  /**
   * Whether the task's next step waits on the checks: elsewhere a pipeline dying on infrastructure
   * is nobody's wait.
   */
  public boolean applies(String taskId) {
    return stateService
        .task(taskId)
        .filter(task -> FlowRules.waitsOnTheHost(task.standing().status()))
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
                && (FlowRules.checkedWhereItLanded(task.standing().status())
                    || (FlowRules.waitsOnTheHost(task.standing().status())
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
