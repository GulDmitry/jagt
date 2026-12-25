package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.round.RoundReading;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.observe.JobName;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Whose fault a red read is, asked of the host and never of a model: infrastructure is waited out
 * by arming a retry, anything else, a pipeline that cannot be read included, is the session's.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedCauses {

  private final CodeHost codeHost;
  private final InfraRetries retries;
  private final InfraRetryReads reads;
  private final InfraWaitProperties properties;

  private void clearRetries(String taskId, Pipeline checks) {
    if (!reads.applies(taskId)) {
      return;
    }
    if (checks == Pipeline.GREEN) {
      retries.clearAll(taskId);
    } else {
      retries.clearArmed(taskId);
    }
  }

  public Verdict judge(RoundReading.Round round, Pipeline checks) {
    String taskId = round.task().taskId();
    if (checks != Pipeline.RED) {
      clearRetries(taskId, checks);
      return Verdict.CODE;
    }
    String url = round.facts().pipeline().url();
    if (url.isBlank() || !reads.applies(taskId)) {
      return Verdict.CODE;
    }
    return judgeRed(round.task(), url);
  }

  /**
   * The round's failed jobs, by name; none where the round names no pipeline or the host could not
   * list them.
   */
  public List<JobName> failing(RoundReading.Round round) {
    String url = round.facts().pipeline().url();
    if (url.isBlank()) {
      return List.of();
    }
    Answer<List<FailedJob>> failed = codeHost.failedJobs(round.task().project(), url);
    return failed.facts().stream()
        .flatMap(List::stream)
        .map(FailedJob::name)
        .sorted()
        .map(JobName::new)
        .toList();
  }

  /**
   * The same ask of the pipeline a deploy commit ran, which no round of the review request carries.
   */
  public Verdict judgeDeploy(TaskProject taskProject, String pipelineUrl) {
    return pipelineUrl.isBlank() ? Verdict.CODE : judgeRed(taskProject, pipelineUrl);
  }

  /** The deploy's pipeline went green: no retry is owed for it. */
  public void deployStands(String taskId) {
    retries.clearAll(taskId);
  }

  private Verdict judgeRed(TaskProject taskProject, String pipelineUrl) {
    String taskId = taskProject.taskId();
    if (!properties.waits()) {
      return Verdict.CODE;
    }
    Answer<List<FailedJob>> failed = codeHost.failedJobs(taskProject.project(), pipelineUrl);
    if (failed.facts().isEmpty()) {
      log.atWarn()
          .setMessage("failed jobs unreadable")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", failed.failure())
          .log();
      return Verdict.CODE;
    }
    if (RedCause.of(failed.facts().get()) == RedCause.CODE) {
      retries.clearAll(taskId);
      return new Verdict(
          RedCause.CODE,
          false,
          "",
          failed.facts().get().stream()
              .map(job ->
                  job.reason().isEmpty() ? job.name() : job.name() + " (" + job.reason() + ")")
              .collect(Collectors.joining(", ")));
    }
    return waitOut(taskProject, pipelineUrl, failed.facts().get());
  }

  private Verdict waitOut(TaskProject taskProject, String pipelineUrl, List<FailedJob> failed) {
    String taskId = taskProject.taskId();
    String jobs = failed.stream().map(FailedJob::name).collect(Collectors.joining(", "));
    String reasons =
        failed.stream().map(FailedJob::reason).distinct().collect(Collectors.joining(", "));
    Optional<InfraRetry> armed = retries.arm(taskProject, pipelineUrl, jobs, reasons);
    return armed.isPresent()
        ? new Verdict(RedCause.INFRASTRUCTURE, true, reads.reading(taskId))
        : Verdict.CODE;
  }

  /**
   * {@code waiting} says what is armed, blank where nothing is; {@code failed} names each failed
   * job with its reason, blank where none was read.
   */
  public record Verdict(RedCause cause, boolean retryLeft, String waiting, String failed) {

    public static final Verdict CODE = new Verdict(RedCause.CODE, false, "", "");

    public Verdict(RedCause cause, boolean retryLeft, String waiting) {
      this(cause, retryLeft, waiting, "");
    }
  }
}
