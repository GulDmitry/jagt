package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi.api;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Reads a request's discussions through {@code glab}, as its open threads and as its round. */
@RequiredArgsConstructor
@Slf4j
final class GitLabDiscussions {

  private static final int PAGE_SIZE = 100;
  private static final int MAX_PAGES = 50;

  private final HostCli cli;

  Answer<OpenThreads> openThreads(HostAddress address, String requestUrl) {
    return HostAnswers.then(
        signedIn(address),
        me ->
            HostAnswers.then(
                pages(address),
                read ->
                    new Answer<>(
                        Optional.of(GitLabThreads.of(read.pages(), me, requestUrl)),
                        TokenUsage.NONE)));
  }

  Answer<RoundIds> roundIds(HostAddress address) {
    return HostAnswers.then(
        signedIn(address),
        me ->
            HostAnswers.then(
                cli.parsed(
                    cli.run(address.hostname(), api(address, "/merge_requests/" + address.id())),
                    GitLabRequestReplies::head),
                head -> roundOf(address, me, head)));
  }

  private Answer<RoundIds> roundOf(HostAddress address, String me, Optional<HostId> head) {
    return HostAnswers.then(
        pages(address),
        read ->
            new Answer<>(
                Optional.of(GitLabThreads.roundIds(read.pages(), read.capped(), me, head)),
                TokenUsage.NONE));
  }

  private Answer<String> signedIn(HostAddress address) {
    return cli.parsed(
        cli.run(address.hostname(), List.of("api", "--hostname", address.hostname(), "user")),
        GitLabRequestReplies::username);
  }

  private Answer<Pages> pages(HostAddress address) {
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
        return held(pages, false);
      }
    }
    log.atWarn()
        .setMessage("request discussions capped")
        .addKeyValue("request", address.id())
        .addKeyValue("pages", MAX_PAGES)
        .addKeyValue("cause", "the request holds more discussions than the pages read")
        .addKeyValue("effect", "the thread count is a floor")
        .log();
    return held(pages, true);
  }

  private static Answer<Pages> held(List<String> pages, boolean capped) {
    return new Answer<>(Optional.of(new Pages(pages, capped)), TokenUsage.NONE);
  }

  private record Pages(List<String> pages, boolean capped) {}
}
