package dev.jagt.orchestrator.service.deploy;

import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What the retries of a pipeline that died on infrastructure answer about a task. */
@Component
@RequiredArgsConstructor
public class InfraRetryReads {

  private final StateService stateService;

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
