package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.adapter.codehost.offline.NoCodeHost;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Asks the driver of the code host the project's {@code jagt.yml} chose, read on every call. */
@Component
@RequiredArgsConstructor
public class ChosenCodeHost implements CodeHost {

  private final ConfigService configService;
  private final List<CodeHostDriver> drivers;

  @Override
  public Answer<List<FailedJob>> failedJobs(String project, String pipelineUrl) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.pipelines().failedJobs(host, pipelineUrl));
  }

  @Override
  public Answer<String> retryFailed(String project, String pipelineUrl) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.pipelines().retryFailed(host, pipelineUrl));
  }

  @Override
  public Answer<String> closeRequest(
      String project, @Nullable String remoteUrl, String requestUrl) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) ->
            NoCodeHost.ID.equals(driver.id())
                ? driver.requests().closeRequest(host, requestUrl)
                : LinkRefusal.of(remoteUrl, host.host().name(), requestUrl)
                    .map(refusal -> refusal.refused(project, requestUrl))
                    .orElseGet(() -> driver.requests().closeRequest(host, requestUrl)));
  }

  @Override
  public Answer<String> openRequest(String project, String remoteUrl, RequestDraft draft) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.requests().openRequest(host, remoteUrl, draft));
  }

  @Override
  public Answer<String> openRequestOf(String project, String remoteUrl, String branch) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.requests().openRequestOf(host, remoteUrl, branch));
  }

  @Override
  public Answer<OpenThreads> openThreads(String project, String requestUrl) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.requests().openThreads(host, requestUrl));
  }

  @Override
  public Answer<List<String>> resolvedNotes(String project, String requestUrl) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.requests().resolvedNotes(host, requestUrl));
  }

  @Override
  public Answer<String> requestFingerprint(String project, String requestUrl) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.requests().requestFingerprint(host, requestUrl));
  }

  @Override
  public Answer<CommitPipeline> onCommit(String project, String remoteUrl, String sha) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.pipelines().onCommit(host, remoteUrl, sha));
  }

  @Override
  public Answer<CommitPipeline> onBranchSince(
      String project, String remoteUrl, String branch, String sha) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.pipelines().onBranchSince(host, remoteUrl, branch, sha));
  }
}
