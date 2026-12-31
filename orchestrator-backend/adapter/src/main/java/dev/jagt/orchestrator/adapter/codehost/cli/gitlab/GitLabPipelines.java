package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi.api;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.BranchTip;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi;
import dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabDeployJobs;
import dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabPipelineReplies;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/** Reads and re-runs a pipeline through {@code glab}. */
final class GitLabPipelines implements PipelineDriver {

  private static final String MARKER = "/pipelines/";

  private final HostCli cli;
  private final GitLabFailedJobs failed;
  private final GitLabDeployJobs deployJobs;

  GitLabPipelines(HostCli cli) {
    this.cli = cli;
    failed = new GitLabFailedJobs(cli);
    deployJobs = new GitLabDeployJobs(cli);
  }

  @Override
  public Answer<List<FailedJob>> failedJobs(HostSettings host, String pipelineUrl) {
    return HostAddress.ofPipeline(pipelineUrl, MARKER, true)
        .map(failed::of)
        .orElseGet(() -> HostAnswers.notPipeline(pipelineUrl));
  }

  @Override
  public Answer<String> retryFailed(HostSettings host, String pipelineUrl) {
    return HostAddress.ofPipeline(pipelineUrl, MARKER, true)
        .map(this::retried)
        .orElseGet(() -> HostAnswers.notPipeline(pipelineUrl));
  }

  private Answer<String> retried(HostAddress address) {
    String path =
        cli.parsed(
                cli.run(address.hostname(), GitLabApi.failedJobsOf(address)),
                GitLabPipelineReplies::requestWithExpiredArtifacts)
            .facts()
            .flatMap(request -> request)
            .map(iid -> "/merge_requests/" + iid + "/pipelines")
            .orElse("/pipelines/" + address.id() + "/retry");
    return cli.run(address.hostname(), api(address, "-X", "POST", path));
  }

  @Override
  public Answer<CommitPipeline> onCommit(HostSettings host, String remoteUrl, String sha) {
    return HostAddress.ofRemote(remoteUrl, sha, host.host().name(), true)
        .map(address ->
            cli.parsed(
                cli.run(
                    address.hostname(),
                    api(address, "/pipelines?sha=" + address.id() + "&per_page=1")),
                GitLabPipelineReplies::pipeline))
        .orElseGet(() -> new Answer<>(Optional.of(CommitPipeline.unhosted()), TokenUsage.NONE));
  }

  @Override
  public Answer<CommitPipeline> onBranchSince(
      HostSettings host, String remoteUrl, String branch, String sha) {
    // Any source, as onCommit reads its commit's newest: a scheduled or API pipeline runs the
    // branch's CI too.
    return HostAddress.ofRemote(remoteUrl, sha, host.host().name(), true)
        .map(address -> branchPipelineSince(address, branch, sha))
        .orElseGet(() -> new Answer<>(Optional.of(CommitPipeline.unhosted()), TokenUsage.NONE));
  }

  @Override
  public Answer<DeployJob> deployJobOn(HostSettings host, String remoteUrl, String sha) {
    return HostAddress.ofRemote(remoteUrl, sha, host.host().name(), true)
        .map(deployJobs::on)
        .orElseGet(Answer::unavailable);
  }

  private Answer<CommitPipeline> branchPipelineSince(
      HostAddress address, String branch, String sha) {
    return cli.newestSince(
        address.hostname(),
        api(
            address,
            "/pipelines?ref="
                + URLEncoder.encode(branch, StandardCharsets.UTF_8)
                + "&scope=finished&per_page=1"),
        GitLabPipelineReplies::newest,
        sha,
        newest -> mergeBase(address, sha, newest),
        base -> GitLabPipelineReplies.mergeBaseIs(base, sha));
  }

  private Answer<String> mergeBase(HostAddress address, String sha, BranchTip newest) {
    return cli.run(
        address.hostname(),
        api(address, "/repository/merge_base?refs[]=" + sha + "&refs[]=" + newest.sha()));
  }
}
