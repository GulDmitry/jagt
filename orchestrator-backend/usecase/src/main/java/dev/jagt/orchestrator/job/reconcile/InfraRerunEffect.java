package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * A pipeline the host said died on infrastructure, once its wait is over and the host still says
 * so: its failed jobs run again. The one place jagt writes to a code host for it.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class InfraRerunEffect implements StepEffect {

  private final InfraRetries retries;
  private final InfraRetryReads reads;
  private final CodeHost codeHost;
  private final TaskStops stops;

  @Override
  public ProgressStep step() {
    return new ProgressStep.InfraRerun();
  }

  @Override
  public void rerun(String taskId) {}

  @Override
  public void retry(String taskId) {
    retries
        .armed(taskId)
        .ifPresent(
            armed -> OriginContext.runAs(ActionOrigin.JAGT, () -> rerunArmed(taskId, armed)));
  }

  @Override
  public void restart(String taskId) {}

  @Override
  public String evidence(String taskId, TaskStop stop) {
    return retries.spent(taskId).orElse(stop.evidence());
  }

  private void rerunArmed(String taskId, InfraRetry armed) {
    if (!reads.stillWaiting(taskId) || !stops.moveDue(taskId)) {
      retries.clearArmed(taskId);
      return;
    }
    Answer<List<FailedJob>> failed = codeHost.failedJobs(armed.project(), armed.pipelineUrl());
    if (failed.reach().isPresent()) {
      return;
    }
    if (failed.facts().isEmpty()) {
      stops.stop(taskId, TaskStop.Trigger.INFRA, failed.failure());
    } else if (RedCause.of(failed.facts().get()) == RedCause.INFRASTRUCTURE) {
      send(taskId, armed);
    } else {
      retries.clearArmed(taskId);
    }
  }

  private void send(String taskId, InfraRetry armed) {
    Answer<String> sent = codeHost.retryFailed(armed.project(), armed.pipelineUrl());
    if (sent.facts().isPresent()) {
      retries.sent(taskId, armed);
      log.atInfo()
          .setMessage("pipeline retried")
          .addKeyValue("task", taskId)
          .addKeyValue("url", armed.pipelineUrl())
          .addKeyValue("reason", armed.reason())
          .log();
    } else if (sent.reach().isEmpty()) {
      stops.stop(taskId, TaskStop.Trigger.INFRA, sent.failure());
    }
  }
}
