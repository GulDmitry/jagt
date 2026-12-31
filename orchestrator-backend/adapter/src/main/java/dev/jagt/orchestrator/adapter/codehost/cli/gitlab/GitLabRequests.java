package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi.api;
import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi.createRequest;
import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi.openRequestsOf;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;

/** Opens, closes and reads a request through {@code glab}. */
final class GitLabRequests implements RequestDriver {

  private static final String REQUEST_MARKER = "/merge_requests/";

  private final HostCli cli;
  private final GitLabDiscussions discussions;

  GitLabRequests(HostCli cli) {
    this.cli = cli;
    discussions = new GitLabDiscussions(cli);
  }

  @Override
  public Answer<String> closeRequest(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, true)
        .map(address ->
            cli.run(
                address.hostname(),
                List.of("mr", "close", address.id(), "-R", address.repository())))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public Answer<String> labelRequest(HostSettings host, String requestUrl, List<String> labels) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, true)
        .map(address ->
            cli.run(
                address.hostname(),
                List.of(
                    "mr",
                    "update",
                    address.id(),
                    "--label",
                    String.join(",", labels),
                    "-R",
                    address.repository())))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public Answer<String> openRequest(HostSettings host, String remoteUrl, RequestDraft draft) {
    return HostAddress.ofRemote(remoteUrl, draft.branch(), host.host().name(), true)
        .map(address ->
            HostAnswers.then(
                open(address, draft.branch()),
                open ->
                    open.isEmpty()
                        ? cli.parsed(
                            cli.run(address.hostname(), createRequest(address, draft)),
                            GitLabRequestReplies::createdUrl)
                        : new Answer<>(Optional.of(open), TokenUsage.NONE)))
        .orElseGet(() -> HostAnswers.notRemote(remoteUrl));
  }

  @Override
  public Answer<String> openRequestOf(HostSettings host, String remoteUrl, String branch) {
    return HostAddress.ofRemote(remoteUrl, branch, host.host().name(), true)
        .map(address -> open(address, branch))
        .orElseGet(() -> HostAnswers.notRemote(remoteUrl));
  }

  private Answer<String> open(HostAddress address, String branch) {
    return cli.parsed(
        cli.run(address.hostname(), openRequestsOf(address, branch)),
        GitLabRequestReplies::firstUrl);
  }

  @Override
  public Answer<OpenThreads> openThreads(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, true)
        .map(address -> discussions.openThreads(address, requestUrl))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public Answer<List<String>> resolvedNotes(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, true)
        .map(address ->
            cli.parsed(
                cli.run(
                    address.hostname(),
                    api(address, "/merge_requests/" + address.id() + "/discussions?per_page=100")),
                GitLabRequestReplies::resolved))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public RoundIds roundIds(HostSettings host, String requestUrl) {
    Answer<RoundIds> read =
        HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, true)
            .map(discussions::roundIds)
            .orElseGet(() -> HostAnswers.notRequest(requestUrl));
    return read.facts().orElseGet(() -> RoundIds.unread(Observation.Cause.FAILED));
  }

  @Override
  public Answer<String> requestTitle(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, true)
        .map(address ->
            cli.parsed(
                cli.run(address.hostname(), api(address, "/merge_requests/" + address.id())),
                GitLabRequestReplies::requestTitle))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public Answer<String> requestFingerprint(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, true)
        .map(address ->
            HostAnswers.then(
                cli.parsed(
                    cli.run(address.hostname(), api(address, "/merge_requests/" + address.id())),
                    GitLabRequestReplies::requestState),
                request ->
                    cli.parsed(
                        cli.run(
                            address.hostname(),
                            api(address, "/merge_requests/" + address.id() + "/approvals")),
                        output -> request + GitLabRequestReplies.approvers(output))))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }
}
