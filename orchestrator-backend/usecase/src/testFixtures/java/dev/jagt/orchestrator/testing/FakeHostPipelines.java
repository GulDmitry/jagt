package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.port.codehost.HostPipelines;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FakeHostPipelines implements HostPipelines {

  private static final CommitPipeline NONE = new CommitPipeline("none", "");

  private final Map<String, CommitPipeline> ranOnCommit = new HashMap<>();
  private final Map<String, List<FailedJob>> failedOfRun = new HashMap<>();

  public FakeHostPipelines withRunOn(String sha, CommitPipeline run, List<FailedJob> failed) {
    ranOnCommit.put(sha, run);
    failedOfRun.put(run.url(), failed);
    return this;
  }

  @Override
  public Reading<List<FailedJob>> failedJobs(String project, String pipelineUrl) {
    return failedOfRun.containsKey(pipelineUrl)
        ? new Reading.Read<>(failedOfRun.get(pipelineUrl))
        : new Reading.Unreadable<>(Observation.Cause.FAILED);
  }

  @Override
  public Answer<String> retryFailed(String project, String pipelineUrl) {
    return failedOfRun.containsKey(pipelineUrl)
        ? said("rerun " + pipelineUrl)
        : Answer.failed(TokenUsage.NONE, "no pipeline at " + pipelineUrl);
  }

  @Override
  public Reading<CommitPipeline> onCommit(String project, String remoteUrl, String sha) {
    return new Reading.Read<>(ranOnCommit.getOrDefault(sha, NONE));
  }

  @Override
  public Reading<CommitPipeline> onBranchSince(
      String project, String remoteUrl, String branch, String sha) {
    return new Reading.Read<>(NONE);
  }

  @Override
  public Reading<DeployJob> deployJobOn(String project, String remoteUrl, String sha) {
    return new Reading.Gone<>();
  }

  static <T> Answer<T> said(T facts) {
    return new Answer<>(Optional.of(facts), TokenUsage.NONE);
  }
}
