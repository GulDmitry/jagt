package dev.jagt.orchestrator.service.deploy;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The re-runs of a pipeline that died on infrastructure, kept on the task so they outlive a
 * restart: the ones sent since the last lift, and at most one armed. Only the host's own verdict
 * arms one; the reconcile job's rerun row sends it, and stops the task once the reruns are spent.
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
      TaskProject taskProject, String pipelineUrl, String jobs, String reason) {
    AtomicReference<Optional<InfraRetry>> armed = new AtomicReference<>(Optional.empty());
    stateService.reduce(
        taskProject.taskId(),
        (reducer, task) ->
            armOn(reducer, task, taskProject.project(), pipelineUrl, jobs, reason, armed));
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
    Optional<Duration> wait =
        sent.size() >= ProgressStep.InfraRerun.RERUNS
            ? Optional.of(Duration.ZERO)
            : properties.before(sent.size()).or(properties::last);
    Optional<InfraRetry> next =
        wait.map(due ->
            InfraRetry.armed(
                clock.millis() + due.toMillis(),
                project,
                pipelineUrl,
                jobs,
                reason,
                sent.size() + 1,
                ProgressStep.InfraRerun.RERUNS));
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

  /** The retry armed on the task, if one waits. */
  public Optional<InfraRetry> armed(String taskId) {
    return stateService
        .task(taskId)
        .flatMap(task -> InfraRetry.pending(task.checks().infraRetries()));
  }

  /** What the retries sent since the last lift died of, as a stop's evidence; empty where none. */
  public Optional<String> spent(String taskId) {
    return stateService
        .task(taskId)
        .map(task -> InfraRetry.sentSince(task.checks().infraRetries(), task.round().trailOrNone()))
        .filter(sent -> !sent.isEmpty())
        .map(sent ->
            sent.getLast().jobs()
                + ": "
                + sent.getLast().reason()
                + ", "
                + sent.size()
                + " reruns");
  }
}
