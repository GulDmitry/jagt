package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Re-runs a pipeline the host said died on infrastructure, once its wait is over and the host still
 * says so. The one place jagt writes to a code host.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class InfraRetryJob implements BackgroundJob {

  private final InfraRetries retries;
  private final InfraRetryReads reads;
  private final CodeHost codeHost;
  private final TaskStops stops;
  private final JobFaults faults;

  @Override
  public String id() {
    return "infra-retry";
  }

  @Override
  public String describe() {
    return "re-run a pipeline that died on infrastructure once its wait is over";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  // one task's failed retry is reported and never stops the others'
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  @Override
  public void run() {
    for (Map.Entry<String, InfraRetry> due : retries.due().entrySet()) {
      try {
        OriginContext.runAs(ActionOrigin.JAGT, () -> retry(due.getKey(), due.getValue()));
      } catch (RuntimeException e) {
        faults.faulted(Causes.of(e));
        log.atWarn()
            .setMessage("infra retry failed")
            .addKeyValue("task", due.getKey())
            .addKeyValue("cause", Causes.of(e))
            .addKeyValue("effect", "tried again next minute")
            .log();
      }
    }
  }

  private void retry(String taskId, InfraRetry armed) {
    if (!reads.stillWaiting(taskId) || !stops.moveDue(taskId)) {
      retries.clearArmed(taskId);
      return;
    }
    String project = armed.project();
    Answer<List<FailedJob>> failed = codeHost.failedJobs(project, armed.pipelineUrl());
    if (failed.reach().isPresent()) {
      return;
    }
    if (failed.facts().isEmpty()) {
      reads.refused(taskId, failed.failure());
    } else if (RedCause.of(failed.facts().get()) == RedCause.INFRASTRUCTURE) {
      send(taskId, project, armed);
    } else {
      retries.clearArmed(taskId);
    }
  }

  private void send(String taskId, String project, InfraRetry armed) {
    Answer<String> sent = codeHost.retryFailed(project, armed.pipelineUrl());
    if (sent.facts().isPresent()) {
      retries.sent(taskId, armed);
      log.atInfo()
          .setMessage("pipeline retried")
          .addKeyValue("task", taskId)
          .addKeyValue("url", armed.pipelineUrl())
          .addKeyValue("reason", armed.reason())
          .log();
    } else if (sent.reach().isEmpty()) {
      reads.refused(taskId, sent.failure());
    }
  }
}
