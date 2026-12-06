package dev.jagt.orchestrator.adapter.codehost.cli.github;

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
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/** Reads and re-runs a pipeline through {@code gh}. */
@RequiredArgsConstructor
final class GitHubPipelines implements PipelineDriver {

  private static final String MARKER = "/actions/runs/";
  private static final Set<String> AHEAD = Set.of("ahead", "identical");

  private final HostCli cli;

  @Override
  public Answer<List<FailedJob>> failedJobs(HostSettings host, String pipelineUrl) {
    return HostAddress.ofPipeline(pipelineUrl, MARKER, false)
        .map(this::failedJobsOf)
        .orElseGet(() -> HostAnswers.notPipeline(pipelineUrl));
  }

  private Answer<List<FailedJob>> failedJobsOf(HostAddress address) {
    return cli.parsed(
        cli.run(
            address.hostname(),
            List.of(
                "run",
                "view",
                address.id(),
                "--json",
                "conclusion,jobs",
                "-R",
                address.repository())),
        output -> GitHubPipelineReplies.jobs(address, output));
  }

  @Override
  public Answer<String> retryFailed(HostSettings host, String pipelineUrl) {
    return HostAddress.ofPipeline(pipelineUrl, MARKER, false)
        .map(address ->
            cli.run(
                address.hostname(),
                List.of("run", "rerun", address.id(), "--failed", "-R", address.repository())))
        .orElseGet(() -> HostAnswers.notPipeline(pipelineUrl));
  }

  @Override
  public Answer<CommitPipeline> onCommit(HostSettings host, String remoteUrl, String sha) {
    return HostAddress.ofRemote(remoteUrl, sha, host.host().name(), false)
        .map(this::commitPipelineOf)
        .orElseGet(() -> new Answer<>(Optional.of(CommitPipeline.unhosted()), TokenUsage.NONE));
  }

  private Answer<CommitPipeline> commitPipelineOf(HostAddress address) {
    return cli.parsed(
        cli.run(
            address.hostname(),
            List.of(
                "run",
                "list",
                "--commit",
                address.id(),
                "--json",
                "status,conclusion,url",
                "--limit",
                "100",
                "-R",
                address.repository())),
        GitHubPipelineReplies::pipeline);
  }

  @Override
  public Answer<CommitPipeline> onBranchSince(
      HostSettings host, String remoteUrl, String branch, String sha) {
    return HostAddress.ofRemote(remoteUrl, sha, host.host().name(), false)
        .map(address -> branchPipelineSince(address, branch, sha))
        .orElseGet(() -> new Answer<>(Optional.of(CommitPipeline.unhosted()), TokenUsage.NONE));
  }

  private Answer<CommitPipeline> branchPipelineSince(
      HostAddress address, String branch, String sha) {
    return cli.newestSince(
        address.hostname(),
        List.of(
            "run",
            "list",
            "--branch",
            branch,
            "--json",
            "status,conclusion,url,headSha",
            "--limit",
            "100",
            "-R",
            address.repository()),
        GitHubPipelineReplies::newest,
        sha,
        newest -> compared(address, sha, newest),
        status -> AHEAD.contains(status.strip()));
  }

  private Answer<String> compared(HostAddress address, String sha, BranchTip newest) {
    return cli.run(
        address.hostname(),
        List.of(
            "api",
            "--hostname",
            address.hostname(),
            "repos/" + address.project() + "/compare/" + sha + "..." + newest.sha(),
            "--jq",
            ".status"));
  }
}
