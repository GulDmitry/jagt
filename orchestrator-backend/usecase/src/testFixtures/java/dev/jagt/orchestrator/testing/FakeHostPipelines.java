package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.HostPipelines;
import dev.jagt.orchestrator.task.deploy.FailedJob;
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
  public Answer<List<FailedJob>> failedJobs(String project, String pipelineUrl) {
    return failedOfRun.containsKey(pipelineUrl)
        ? said(failedOfRun.get(pipelineUrl))
        : Answer.failed(TokenUsage.NONE, "no pipeline at " + pipelineUrl);
  }

  @Override
  public Answer<String> retryFailed(String project, String pipelineUrl) {
    return failedOfRun.containsKey(pipelineUrl)
        ? said("rerun " + pipelineUrl)
        : Answer.failed(TokenUsage.NONE, "no pipeline at " + pipelineUrl);
  }

  @Override
  public Answer<CommitPipeline> onCommit(String project, String remoteUrl, String sha) {
    return said(ranOnCommit.getOrDefault(sha, NONE));
  }

  @Override
  public Answer<CommitPipeline> onBranchSince(
      String project, String remoteUrl, String branch, String sha) {
    return said(NONE);
  }

  static <T> Answer<T> said(T facts) {
    return new Answer<>(Optional.of(facts), TokenUsage.NONE);
  }
}
