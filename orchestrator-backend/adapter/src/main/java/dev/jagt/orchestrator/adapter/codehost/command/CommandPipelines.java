package dev.jagt.orchestrator.adapter.codehost.command;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/** Reads a commit's pipeline from the project's own command. */
@RequiredArgsConstructor
final class CommandPipelines implements PipelineDriver {

  private static final String VOCABULARY = "success | failed | running | none | unknown";
  private static final String NONE = "none";
  private static final Set<String> STATES =
      Set.of("success", "failed", "running", "none", "unknown");

  private final CommandRun run;

  @Override
  public Answer<List<FailedJob>> failedJobs(HostSettings host, String pipelineUrl) {
    if (host.host().pipelineCommand().isEmpty()) {
      return new Answer<>(Optional.of(List.of()), TokenUsage.NONE);
    }
    Answer<Processes.Result> read =
        run.runReadingInfrastructureDeath(
            host, "pipelineCommand", host.host().pipelineCommand(), Map.of("{sha}", pipelineUrl));
    if (read.facts().isEmpty()) {
      return HostAnswers.failureOf(read);
    }
    boolean infrastructure = read.facts().get().exitCode() != 0;
    return new Answer<>(
        Optional.of(
            infrastructure
                ? List.of(new FailedJob(pipelineUrl, pipelineUrl, "infrastructure", true))
                : List.of()),
        TokenUsage.NONE);
  }

  @Override
  public Answer<String> retryFailed(HostSettings host, String pipelineUrl) {
    if (host.host().retryCommand().isEmpty()) {
      return Answer.failed(TokenUsage.NONE, host.key("retryCommand") + " is not set");
    }
    return run.run(
        host, "retryCommand", host.host().retryCommand(), Map.of("{pipeline}", pipelineUrl));
  }

  @Override
  public Answer<CommitPipeline> onCommit(HostSettings host, String remoteUrl, String sha) {
    if (host.host().pipelineCommand().isEmpty()) {
      return Answer.failed(TokenUsage.NONE, host.key("pipelineCommand") + " is not set");
    }
    Answer<Processes.Result> printed =
        run.runReadingInfrastructureDeath(
            host, "pipelineCommand", host.host().pipelineCommand(), Map.of("{sha}", sha));
    if (printed.facts().isEmpty()) {
      return HostAnswers.failureOf(printed);
    }
    String state = printed.facts().get().stdout().strip().toLowerCase(Locale.ROOT);
    return STATES.contains(state)
        ? new Answer<>(Optional.of(new CommitPipeline(state, named(state, sha))), TokenUsage.NONE)
        : Answer.failed(
            TokenUsage.NONE,
            host.key("pipelineCommand")
                + " printed '"
                + OneLine.clipped(state)
                + "', not one of "
                + VOCABULARY);
  }

  private static String named(String state, String sha) {
    return NONE.equals(state) ? "" : sha;
  }

  @Override
  public Answer<CommitPipeline> onBranchSince(
      HostSettings host, String remoteUrl, String branch, String sha) {
    // The command prints one commit's state: no branch is read, which is no failure.
    return Answer.unavailable();
  }

  @Override
  public Answer<DeployJob> deployJobOn(HostSettings host, String remoteUrl, String sha) {
    // The command prints one commit's state and names no job: no failure.
    return Answer.unavailable();
  }
}
