package dev.jagt.orchestrator.adapter.codehost.cli.github;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Reads the pages of a request's review threads through {@code gh}, whole up to a page cap. */
@RequiredArgsConstructor
@Slf4j
final class GitHubReviewThreads {

  private static final int MAX_PAGES = 50;

  private final HostCli cli;

  <T> Answer<T> read(HostAddress address, String query, Function<Pages, T> read) {
    List<String> pages = new ArrayList<>();
    String after = "";
    for (int page = 0; page < MAX_PAGES; page++) {
      Answer<String> got = cli.run(address.hostname(), graphql(address, query, after));
      Answer<String> cursor = cli.parsed(got, GitHubRequestReplies::nextCursor);
      if (cursor.facts().isEmpty()) {
        return HostAnswers.failureOf(cursor);
      }
      pages.add(got.facts().get());
      after = cursor.facts().get();
      if (after.isEmpty()) {
        break;
      }
    }
    if (!after.isEmpty()) {
      log.atWarn()
          .setMessage("request threads capped")
          .addKeyValue("request", address.id())
          .addKeyValue("pages", MAX_PAGES)
          .addKeyValue("cause", "the request holds more review threads than the pages read")
          .addKeyValue("effect", "the thread count is a floor")
          .log();
    }
    return new Answer<>(
        Optional.of(read.apply(new Pages(pages, !after.isEmpty()))), TokenUsage.NONE);
  }

  private static List<String> graphql(HostAddress address, String query, String after) {
    List<String> command =
        new ArrayList<>(
            List.of(
                "api",
                "graphql",
                "--hostname",
                address.hostname(),
                "-f",
                "query=" + query,
                "-f",
                "owner=" + address.project().split("/", 2)[0],
                "-f",
                "name=" + address.project().substring(address.project().indexOf('/') + 1),
                "-F",
                "number=" + address.id()));
    if (!after.isEmpty()) {
      command.addAll(List.of("-f", "after=" + after));
    }
    return command;
  }

  record Pages(List<String> pages, boolean capped) {}
}
