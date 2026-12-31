package dev.jagt.orchestrator.adapter.codehost.offline;

import dev.jagt.orchestrator.adapter.codehost.CodeHostDriver;
import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;

/**
 * A code host that is never asked: no failed job to read, no pipeline after a commit, nothing to be
 * missing.
 */
abstract class OfflineCodeHost implements CodeHostDriver {

  @Override
  public Answer<String> signedIn(HostSettings host, String hostname) {
    return Answer.unavailable();
  }

  @Override
  public List<Problem> problems(HostSettings host) {
    return List.of();
  }

  abstract static class Pipelines implements PipelineDriver {

    @Override
    public Answer<List<FailedJob>> failedJobs(HostSettings host, String pipelineUrl) {
      return new Answer<>(Optional.of(List.of()), TokenUsage.NONE);
    }

    @Override
    public Answer<CommitPipeline> onBranchSince(
        HostSettings host, String remoteUrl, String branch, String sha) {
      return new Answer<>(Optional.of(new CommitPipeline("none", "")), TokenUsage.NONE);
    }

    @Override
    public Answer<DeployJob> deployJobOn(HostSettings host, String remoteUrl, String sha) {
      return Answer.unavailable();
    }
  }

  abstract static class Requests implements RequestDriver {

    @Override
    public Answer<String> openRequest(HostSettings host, String remoteUrl, RequestDraft draft) {
      return Answer.unavailable();
    }

    @Override
    public Answer<String> openRequestOf(HostSettings host, String remoteUrl, String branch) {
      return Answer.unavailable();
    }

    @Override
    public Answer<OpenThreads> openThreads(HostSettings host, String requestUrl) {
      return new Answer<>(Optional.of(OpenThreads.NONE), TokenUsage.NONE);
    }

    @Override
    public Answer<List<String>> resolvedNotes(HostSettings host, String requestUrl) {
      return new Answer<>(Optional.of(List.of()), TokenUsage.NONE);
    }

    @Override
    public Answer<String> requestFingerprint(HostSettings host, String requestUrl) {
      return Answer.unavailable();
    }

    @Override
    public RoundIds roundIds(HostSettings host, String requestUrl) {
      return RoundIds.unread(Observation.Cause.FAILED);
    }
  }
}
