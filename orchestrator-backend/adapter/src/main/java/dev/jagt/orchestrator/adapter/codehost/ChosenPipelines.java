package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.port.codehost.HostPipelines;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import java.util.function.BiFunction;
import lombok.extern.slf4j.Slf4j;

/**
 * The pipeline half of {@link HostPipelines}, asked of the driver the project's code host chose. A
 * read that reached the host and failed is logged here once with the host's own words; a lost reach
 * is the reach ledger's.
 */
@Slf4j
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

  final <T> Reading<T> read(
      String project, BiFunction<CodeHostDriver, HostSettings, Answer<T>> question) {
    Answer<T> answer = ask(project, question);
    Reading<T> reading = HostAnswers.reading(answer);
    if (reading instanceof Reading.Unreadable<T> unreadable
        && unreadable.cause() == Observation.Cause.FAILED) {
      log.atWarn()
          .setMessage("code host read failed")
          .addKeyValue("project", project)
          .addKeyValue("cause", OneLine.clipped(answer.failure()))
          .log();
    }
    return reading;
  }

  @Override
  public Reading<List<FailedJob>> failedJobs(String project, String pipelineUrl) {
    return read(project, (driver, host) -> driver.pipelines().failedJobs(host, pipelineUrl));
  }

  @Override
  public Answer<String> retryFailed(String project, String pipelineUrl) {
    return ask(project, (driver, host) -> driver.pipelines().retryFailed(host, pipelineUrl));
  }

  @Override
  public Reading<CommitPipeline> onCommit(String project, String remoteUrl, String sha) {
    return read(project, (driver, host) -> driver.pipelines().onCommit(host, remoteUrl, sha));
  }

  @Override
  public Reading<CommitPipeline> onBranchSince(
      String project, String remoteUrl, String branch, String sha) {
    return read(
        project, (driver, host) -> driver.pipelines().onBranchSince(host, remoteUrl, branch, sha));
  }

  @Override
  public Reading<DeployJob> deployJobOn(String project, String remoteUrl, String sha) {
    return read(project, (driver, host) -> driver.pipelines().deployJobOn(host, remoteUrl, sha));
  }
}
