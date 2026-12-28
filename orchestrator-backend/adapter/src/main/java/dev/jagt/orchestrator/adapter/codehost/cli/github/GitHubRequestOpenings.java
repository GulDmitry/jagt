package dev.jagt.orchestrator.adapter.codehost.cli.github;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Finds the open request of a branch and opens one where none is, through {@code gh}. */
final class GitHubRequestOpenings {

  private final HostCli cli;

  GitHubRequestOpenings(HostCli cli) {
    this.cli = cli;
  }

  Answer<String> openOrFind(HostSettings host, String remoteUrl, RequestDraft draft) {
    return HostAddress.ofRemote(remoteUrl, draft.branch(), host.host().name(), false)
        .map(address ->
            HostAnswers.then(
                open(address, draft.branch()),
                open ->
                    open.isEmpty()
                        ? cli.run(address.hostname(), create(address, draft))
                            .map(GitHubRequestReplies::lastLine)
                        : new Answer<>(Optional.of(open), TokenUsage.NONE)))
        .orElseGet(() -> HostAnswers.notRemote(remoteUrl));
  }

  Answer<String> openOf(HostSettings host, String remoteUrl, String branch) {
    return HostAddress.ofRemote(remoteUrl, branch, host.host().name(), false)
        .map(address -> open(address, branch))
        .orElseGet(() -> HostAnswers.notRemote(remoteUrl));
  }

  private Answer<String> open(HostAddress address, String branch) {
    return cli.parsed(
        cli.run(
            address.hostname(),
            List.of(
                "pr",
                "list",
                "--head",
                branch,
                "--state",
                "open",
                "--json",
                "url",
                "--limit",
                "1",
                "-R",
                address.repository())),
        GitHubRequestReplies::url);
  }

  private static List<String> create(HostAddress address, RequestDraft draft) {
    List<String> command =
        new ArrayList<>(
            List.of(
                "pr",
                "create",
                "--head",
                draft.branch(),
                "--base",
                draft.target(),
                "--title",
                draft.title(),
                "--body",
                draft.description(),
                "-R",
                address.repository()));
    draft.labels().forEach(label -> command.addAll(List.of("--label", label)));
    return command;
  }
}
