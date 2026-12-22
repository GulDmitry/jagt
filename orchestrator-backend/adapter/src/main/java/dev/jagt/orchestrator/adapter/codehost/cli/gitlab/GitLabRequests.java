package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.GitLabApi.api;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Opens, closes and reads a request through {@code glab}. */
@RequiredArgsConstructor
@Slf4j
final class GitLabRequests implements RequestDriver {

  private static final String REQUEST_MARKER = "/merge_requests/";
  private static final int PAGE_SIZE = 100;
  private static final int MAX_PAGES = 50;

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
  public Answer<OpenThreads> openThreads(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, true)
        .map(address -> openThreadsOf(address, requestUrl))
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

  private Answer<OpenThreads> openThreadsOf(HostAddress address, String requestUrl) {
    return HostAnswers.then(
        cli.parsed(
            cli.run(address.hostname(), List.of("api", "--hostname", address.hostname(), "user")),
            GitLabRequestReplies::username),
        me ->
            HostAnswers.then(
                discussionPages(address),
                pages ->
                    new Answer<>(
                        Optional.of(GitLabThreads.of(pages, me, requestUrl)), TokenUsage.NONE)));
  }

  private Answer<List<String>> discussionPages(HostAddress address) {
    List<String> pages = new ArrayList<>();
    for (int page = 1; page <= MAX_PAGES; page++) {
      Answer<String> read =
          cli.run(
              address.hostname(),
              api(
                  address,
                  "/merge_requests/"
                      + address.id()
                      + "/discussions?per_page="
                      + PAGE_SIZE
                      + "&page="
                      + page));
      Answer<Integer> size = cli.parsed(read, GitLabThreads::size);
      if (size.facts().isEmpty()) {
        return HostAnswers.failureOf(size);
      }
      pages.add(read.facts().get());
      if (size.facts().get() < PAGE_SIZE) {
        return new Answer<>(Optional.of(pages), TokenUsage.NONE);
      }
    }
    log.atWarn()
        .setMessage("request discussions capped")
        .addKeyValue("request", address.id())
        .addKeyValue("pages", MAX_PAGES)
        .addKeyValue("cause", "the request holds more discussions than the pages read")
        .addKeyValue("effect", "the thread count is a floor")
        .log();
    return new Answer<>(Optional.of(pages), TokenUsage.NONE);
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
