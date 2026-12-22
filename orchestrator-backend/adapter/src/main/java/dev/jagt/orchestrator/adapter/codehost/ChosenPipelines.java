package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.HostPipelines;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import java.util.List;
import java.util.function.BiFunction;

/**
 * The pipeline half of {@link HostPipelines}, asked of the driver the project's code host chose.
 */
abstract class ChosenPipelines implements HostPipelines {

  private final ConfigService configService;
  private final List<CodeHostDriver> drivers;

  ChosenPipelines(ConfigService configService, List<CodeHostDriver> drivers) {
    this.configService = configService;
    this.drivers = drivers;
  }

  final <T> Answer<T> ask(
      String project, BiFunction<CodeHostDriver, HostSettings, Answer<T>> question) {
    return CodeHostChoice.ask(configService, project, drivers, CodeHostDriver::kinds, question);
  }

  @Override
  public Answer<List<FailedJob>> failedJobs(String project, String pipelineUrl) {
    return ask(project, (driver, host) -> driver.pipelines().failedJobs(host, pipelineUrl));
  }

  @Override
  public Answer<String> retryFailed(String project, String pipelineUrl) {
    return ask(project, (driver, host) -> driver.pipelines().retryFailed(host, pipelineUrl));
  }

  @Override
  public Answer<CommitPipeline> onCommit(String project, String remoteUrl, String sha) {
    return ask(project, (driver, host) -> driver.pipelines().onCommit(host, remoteUrl, sha));
  }

  @Override
  public Answer<CommitPipeline> onBranchSince(
      String project, String remoteUrl, String branch, String sha) {
    return ask(
        project, (driver, host) -> driver.pipelines().onBranchSince(host, remoteUrl, branch, sha));
  }
}
