package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import java.util.List;

/** The pipeline reads and re-runs of one kind of code host, in jagt's own words. */
public interface PipelineDriver {

  Answer<List<FailedJob>> failedJobs(HostSettings host, String pipelineUrl);

  Answer<String> retryFailed(HostSettings host, String pipelineUrl);

  Answer<CommitPipeline> onCommit(HostSettings host, String remoteUrl, String sha);

  Answer<CommitPipeline> onBranchSince(
      HostSettings host, String remoteUrl, String branch, String sha);

  Answer<DeployJob> deployJobOn(HostSettings host, String remoteUrl, String sha);
}
