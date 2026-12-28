package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.GitLabApi.api;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.BranchTip;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/** Reads and re-runs a pipeline through {@code glab}. */
@RequiredArgsConstructor
final class GitLabPipelines implements PipelineDriver {

  private static final String MARKER = "/pipelines/";
  private static final String SCRIPT_FAILURE = "script_failure";

  private final HostCli cli;

  @Override
  public Answer<List<FailedJob>> failedJobs(HostSettings host, String pipelineUrl) {
    return HostAddress.ofPipeline(pipelineUrl, MARKER, true)
        .map(this::failedJobsOf)
        .orElseGet(() -> HostAnswers.notPipeline(pipelineUrl));
  }

  private Answer<List<FailedJob>> failedJobsOf(HostAddress address) {
    return HostAnswers.then(
        cli.parsed(
            cli.run(
                address.hostname(),
                api(address, "/pipelines/" + address.id() + "/jobs?scope[]=failed&per_page=100")),
            GitLabPipelineReplies::jobs),
        jobs ->
            new Answer<>(
                Optional.of(jobs.stream().map(job -> read(address, job)).toList()),
                TokenUsage.NONE));
  }

  private FailedJob read(HostAddress address, FailedJob job) {
    if (job.infrastructure() || !SCRIPT_FAILURE.equals(job.reason())) {
      return job;
    }
    Answer<String> trace =
        cli.run(address.hostname(), api(address, "/jobs/" + job.id() + "/trace"));
    return trace.facts().filter(GitLabJobTraces::endedBeforeScript).isPresent()
        ? new FailedJob(job.id(), job.name(), job.reason(), true)
        : job;
  }

  @Override
  public Answer<String> retryFailed(HostSettings host, String pipelineUrl) {
    return HostAddress.ofPipeline(pipelineUrl, MARKER, true)
        .map(address ->
            cli.run(
                address.hostname(),
                api(address, "-X", "POST", "/pipelines/" + address.id() + "/retry")))
        .orElseGet(() -> HostAnswers.notPipeline(pipelineUrl));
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
