package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record FakeCodeHost(Answer<List<String>> notes) implements CodeHost {

  @Override
  public Answer<List<FailedJob>> failedJobs(String project, String pipelineUrl) {
    return Answer.unavailable();
  }

  @Override
  public Answer<String> retryFailed(String project, String pipelineUrl) {
    return Answer.unavailable();
  }

  @Override
  public Answer<String> closeRequest(
      String project, @Nullable String remoteUrl, String requestUrl) {
    return Answer.unavailable();
  }

  @Override
  public Answer<String> labelRequest(String project, String requestUrl, List<String> labels) {
    return Answer.unavailable();
  }

  @Override
  public Answer<String> openRequest(String project, String remoteUrl, RequestDraft draft) {
    return Answer.unavailable();
  }

  @Override
  public Answer<String> openRequestOf(String project, String remoteUrl, String branch) {
    return Answer.unavailable();
  }

  @Override
  public Answer<OpenThreads> openThreads(String project, String requestUrl) {
    return Answer.unavailable();
  }

  @Override
  public Answer<List<String>> resolvedNotes(String project, String requestUrl) {
    return notes;
  }

  @Override
  public Answer<String> requestFingerprint(String project, String requestUrl) {
    return Answer.unavailable();
  }

  @Override
  public Answer<CommitPipeline> onCommit(String project, String remoteUrl, String sha) {
    return Answer.unavailable();
  }

  @Override
  public Answer<CommitPipeline> onBranchSince(
      String project, String remoteUrl, String branch, String sha) {
    return Answer.unavailable();
  }

  @Override
  public RoundIds roundIds(String project, String requestUrl, String pipelineUrl) {
    return RoundIds.unread(Observation.Cause.FAILED);
  }
}
