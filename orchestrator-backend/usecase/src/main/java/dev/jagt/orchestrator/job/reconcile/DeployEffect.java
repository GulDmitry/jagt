package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.job.deploy.DeployPress;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.time.Clock;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * A deploy in flight: a pipeline red on the code re-run once per push, a press that stopped part
 * way finished from its recorded steps, and the approved request pressed once where jagt deploys on
 * approval. A re-run is recorded before it is sent, so a restart never sends it again.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DeployEffect implements StepEffect {

  private final CodeHost codeHost;
  private final StateService stateService;
  private final Clock clock;
  private final DeployPress press;

  @Override
  public ProgressStep step() {
    return new ProgressStep.Deploy();
  }

  @Override
  public void rerun(String taskId) {
    stateService
        .task(taskId)
        .map(task -> task.work().deploymentOrNone())
        .ifPresent(deployment ->
            deployment.targets().stream()
                .filter(Deployment.Target::redPending)
                .forEach(target -> rerunRed(taskId, target)));
  }

  @Override
  public void retry(String taskId) {
    press.finish(taskId);
  }

  @Override
  public void restart(String taskId) {}

  @Override
  public void settled(String taskId) {
    press.onApproval(taskId);
  }

  private void rerunRed(String taskId, Deployment.Target target) {
    String project = target.project();
    String url = Objects.requireNonNull(target.redUrl());
    DeployStep.Retried retried =
        new DeployStep.Retried(project, Objects.requireNonNull(target.tip()));
    stateService.reduce(
        taskId, (reducer, task) -> reducer.deploys().deployStepped(task, retried, clock.millis()));
    Answer<String> sent = codeHost.retryFailed(project, url);
    if (sent.facts().isPresent()) {
      log.atInfo()
          .setMessage("deploy pipeline retried")
          .addKeyValue("task", taskId)
          .addKeyValue("project", project)
          .addKeyValue("url", url)
          .log();
    } else {
      log.atWarn()
          .setMessage("deploy pipeline not retried")
          .addKeyValue("task", taskId)
          .addKeyValue("project", project)
          .addKeyValue("cause", sent.failure())
          .addKeyValue("effect", "the red is handed back as it stands")
          .log();
    }
  }
}
