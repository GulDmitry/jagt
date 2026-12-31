package dev.jagt.orchestrator.port.codehost;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;

/** The pipeline half of the code host: why jobs failed, their re-run, what ran on a commit. */
public interface HostPipelines {

  /**
   * The failed jobs of the pipeline at {@code pipelineUrl}, each told apart as infrastructure or
   * code. A host jagt could not reach, or whose credential refused, is {@code Unreadable} with
   * {@code UNREACHED} or {@code Refused}: jagt's lost reach, no failure of the read.
   */
  Reading<List<FailedJob>> failedJobs(String project, String pipelineUrl);

  /**
   * Re-runs only what failed; the failure carries the host's or the tool's own words for a refusal.
   */
  Answer<String> retryFailed(String project, String pipelineUrl);

  /**
   * The pipeline the host ran for {@code sha} in the repository at {@code remoteUrl}; the worst of
   * several, none read as {@code none}.
   */
  Reading<CommitPipeline> onCommit(String project, String remoteUrl, String sha);

  /**
   * The newest finished pipeline on {@code branch} whose commit has {@code sha} as an ancestor or
   * is it; none read as {@code none}.
   */
  Reading<CommitPipeline> onBranchSince(
      String project, String remoteUrl, String branch, String sha);

  /**
   * The deploy job green in a pipeline on a commit holding {@code sha} in the repository at {@code
   * remoteUrl}, child pipelines searched; a host with none, or that names no job, is {@code Gone}.
   */
  Reading<DeployJob> deployJobOn(String project, String remoteUrl, String sha);
}
