package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.adapter.codehost.offline.NoCodeHost;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.stop.RequestLabels;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Asks the driver of the code host the project's {@code jagt.yml} chose, read on every call. */
@Component
public class ChosenCodeHost extends ChosenPipelines implements CodeHost {

  public ChosenCodeHost(ConfigService configService, List<CodeHostDriver> drivers) {
    super(configService, drivers);
  }

  @Override
  public Answer<String> closeRequest(
      String project, @Nullable String remoteUrl, String requestUrl) {
    return ask(
        project,
        (driver, host) ->
            NoCodeHost.ID.equals(driver.id())
                ? driver.requests().closeRequest(host, requestUrl)
                : LinkRefusal.of(remoteUrl, host.host().name(), requestUrl)
                    .map(refusal -> refusal.refused(project, requestUrl))
                    .orElseGet(() -> driver.requests().closeRequest(host, requestUrl)));
  }

  @Override
  public Answer<String> labelRequest(String project, String requestUrl, List<String> labels) {
    return ask(project, (driver, host) -> driver.requests().labelRequest(host, requestUrl, labels));
  }

  @Override
  public Answer<String> openRequest(String project, String remoteUrl, RequestDraft draft) {
    return ask(
        project,
        (driver, host) ->
            driver
                .requests()
                .openRequest(
                    host,
                    remoteUrl,
                    draft.withLabels(
                        host.host().writes().requestLabels().on(RequestLabels.OPENED))));
  }

  @Override
  public Reading<String> openRequestOf(String project, String remoteUrl, String branch) {
    return read(
        project, (driver, host) -> driver.requests().openRequestOf(host, remoteUrl, branch));
  }

  @Override
  public Reading<OpenThreads> openThreads(String project, String requestUrl) {
    return read(project, (driver, host) -> driver.requests().openThreads(host, requestUrl));
  }

  @Override
  public Reading<List<String>> resolvedNotes(String project, String requestUrl) {
    return read(project, (driver, host) -> driver.requests().resolvedNotes(host, requestUrl));
  }

  @Override
  public Reading<String> requestFingerprint(String project, String requestUrl) {
    return read(project, (driver, host) -> driver.requests().requestFingerprint(host, requestUrl));
  }

  @Override
  public Reading<String> requestTitle(String project, String requestUrl) {
    return read(project, (driver, host) -> driver.requests().requestTitle(host, requestUrl));
  }

  @Override
  public RoundIds roundIds(String project, String requestUrl, String pipelineUrl) {
    return ask(
            project,
            (driver, host) ->
                new Answer<>(
                    Optional.of(roundOf(driver, host, requestUrl, pipelineUrl)), TokenUsage.NONE))
        .facts()
        .orElseGet(() -> RoundIds.unread(Observation.Cause.FAILED));
  }

  private static RoundIds roundOf(
      CodeHostDriver driver, HostSettings host, String requestUrl, String pipelineUrl) {
    RoundIds round = driver.requests().roundIds(host, requestUrl);
    if (!(round instanceof RoundIds.Read read) || pipelineUrl.isBlank()) {
      return round;
    }
    Answer<List<FailedJob>> failed = driver.pipelines().failedJobs(host, pipelineUrl);
    if (failed.facts().isEmpty()) {
      return RoundIds.unread(Observation.Cause.FAILED);
    }
    List<FailedJob> jobs = failed.facts().get();
    if (jobs.stream().anyMatch(job -> job.id().isBlank())) {
      return RoundIds.unread(Observation.Cause.UNPARSED);
    }
    return read.withFailingJobs(jobs.stream().map(job -> new HostId(job.id())).toList());
  }
}
