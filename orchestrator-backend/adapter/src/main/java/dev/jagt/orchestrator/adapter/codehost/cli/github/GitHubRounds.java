package dev.jagt.orchestrator.adapter.codehost.cli.github;

import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.AiLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code gh} prints of a request's threads, read as its round's ids. */
final class GitHubRounds {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private GitHubRounds() {}

  /**
   * The threads awaiting an answer with their newest comment and the head commit; unread where the
   * pages stop short or a thread or comment names no id.
   */
  static RoundIds roundIds(List<String> pages, boolean capped) {
    if (capped) {
      return RoundIds.unread(Observation.Cause.CAPPED);
    }
    String me =
        JSON.readTree(pages.getFirst()).path("data").path("viewer").path("login").asString("");
    List<JsonNode> open = new ArrayList<>();
    for (String page : pages) {
      GitHubRequestReplies.threads(JSON.readTree(page))
          .path("nodes")
          .forEach(thread -> addAwaiting(open, thread, me));
    }
    List<RoundIds.OpenThread> threads =
        open.stream().map(GitHubRounds::openThread).flatMap(Optional::stream).toList();
    return threads.size() < open.size()
        ? RoundIds.unread(Observation.Cause.UNPARSED)
        : new RoundIds.Read(threads, head(JSON.readTree(pages.getFirst())), List.of());
  }

  private static Optional<HostId> head(JsonNode page) {
    String sha =
        page.path("data").path("repository").path("pullRequest").path("headRefOid").asString("");
    return sha.isBlank() ? Optional.empty() : Optional.of(new HostId(sha));
  }

  private static void addAwaiting(List<JsonNode> open, JsonNode thread, String me) {
    JsonNode notes = thread.path("comments").path("nodes");
    JsonNode newest = notes.path(notes.size() - 1);
    String author = newest.path("author").path("login").asString("");
    if (!thread.path("isResolved").asBoolean(false)
        && !newest.isMissingNode()
        && (AiLine.opens(newest.path("body").asString(""))
            || GitHubRequestReplies.notFromMe(author, me))) {
      open.add(thread);
    }
  }

  private static Optional<RoundIds.OpenThread> openThread(JsonNode thread) {
    JsonNode notes = thread.path("comments").path("nodes");
    String id = thread.path("id").asString("");
    String note = notes.path(notes.size() - 1).path("databaseId").asString("");
    return id.isBlank() || note.isBlank()
        ? Optional.empty()
        : Optional.of(new RoundIds.OpenThread(new HostId(id), new HostId(note)));
  }
}
