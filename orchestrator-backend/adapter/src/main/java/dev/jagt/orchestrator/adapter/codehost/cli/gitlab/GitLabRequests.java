package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.GitLabApi.api;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/** Opens, closes and reads a request through {@code glab}. */
@RequiredArgsConstructor
final class GitLabRequests implements RequestDriver {

  private static final String REQUEST_MARKER = "/merge_requests/";

  private final HostCli cli;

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
  public Answer<String> openRequest(HostSettings host, String remoteUrl, RequestDraft draft) {
    return HostAddress.ofRemote(remoteUrl, draft.branch(), host.host().name(), true)
        .map(address ->
            HostAnswers.then(
                open(address, draft.branch()),
                open ->
                    open.isEmpty()
                        ? cli.parsed(
                            cli.run(address.hostname(), create(address, draft)),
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
        cli.run(
            address.hostname(),
            api(
                address,
                "/merge_requests?state=opened&per_page=1&source_branch="
                    + URLEncoder.encode(branch, StandardCharsets.UTF_8))),
        GitLabRequestReplies::firstUrl);
  }

  private static List<String> create(HostAddress address, RequestDraft draft) {
    return List.of(
        "api",
        "--hostname",
        address.hostname(),
        "-X",
        "POST",
        "projects/" + GitLabApi.encoded(address) + "/merge_requests",
        "-f",
        "source_branch=" + draft.branch(),
        "-f",
        "target_branch=" + draft.target(),
        "-f",
        "title=" + draft.title(),
        "-f",
        "description=" + draft.description());
  }

  @Override
  public Answer<List<String>> unresolvedNotes(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, true)
        .map(this::unresolvedOf)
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

  private Answer<List<String>> unresolvedOf(HostAddress address) {
    return HostAnswers.then(
        cli.parsed(
            cli.run(address.hostname(), List.of("api", "--hostname", address.hostname(), "user")),
            GitLabRequestReplies::username),
        me ->
            cli.parsed(
                cli.run(
                    address.hostname(),
                    api(address, "/merge_requests/" + address.id() + "/discussions?per_page=100")),
                output -> GitLabRequestReplies.unresolved(output, me)));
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
