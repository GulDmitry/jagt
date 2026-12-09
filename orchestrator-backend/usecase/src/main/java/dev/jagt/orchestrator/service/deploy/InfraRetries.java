package dev.jagt.orchestrator.service.deploy;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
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
    return next.map(retry -> reducer.deploys().infraArmed(task, retry)).orElse(task);
  }

  /** Forgets the armed retry; the sent ones stay counted. */
  public void clearArmed(String taskId) {
    stateService.reduce(taskId, (reducer, task) -> reducer.deploys().infraCleared(task, false));
  }

  /**
   * Forgets the armed retry and the sent ones: a run that went green or red for the code owes no
   * more.
   */
  public void clearAll(String taskId) {
    stateService.reduce(taskId, (reducer, task) -> reducer.deploys().infraCleared(task, true));
  }

  /** The retry sent: it joins those counted, and the task's history keeps the move. */
  public void sent(String taskId, InfraRetry retry) {
    long now = clock.millis();
    stateService.reduce(
        taskId,
        (reducer, task) ->
            reducer.deploys().infraSent(task, retry, now).withStanding(s -> s.moveRecorded(now)));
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
}
