package dev.jagt.orchestrator.adapter.codehost.cli.github;

import dev.jagt.orchestrator.adapter.codehost.cli.ThreadText;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.task.review.AiLine;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code gh} prints of a request, read as jagt's own words. */
final class GitHubRequestReplies {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private GitHubRequestReplies() {}

  static String url(String output) {
    return JSON.readTree(output).path(0).path("url").asString("");
  }

  static String lastLine(String output) {
    return output.strip().lines().reduce((_, second) -> second).orElse("");
  }

  /** The cursor of the next page of review threads, or {@code ""} where this is the last. */
  static String nextCursor(String output) {
    JsonNode page = threads(JSON.readTree(output)).path("pageInfo");
    return page.path("hasNextPage").asBoolean(false) ? page.path("endCursor").asString("") : "";
  }

  static OpenThreads openThreads(List<String> pages) {
    String me =
        JSON.readTree(pages.getFirst()).path("data").path("viewer").path("login").asString("");
    List<String> ids = new ArrayList<>();
    List<String> unresolved = new ArrayList<>();
    for (String page : pages) {
      threads(JSON.readTree(page))
          .path("nodes")
          .forEach(thread -> collectOpen(ids, unresolved, thread, me));
    }
    return OpenThreads.of(ids, unresolved, me);
  }

  private static JsonNode threads(JsonNode root) {
    return root.path("data").path("repository").path("pullRequest").path("reviewThreads");
  }

  private static void collectOpen(
      List<String> ids, List<String> unresolved, JsonNode thread, String me) {
    JsonNode notes = thread.path("comments").path("nodes");
    JsonNode newest = notes.path(notes.size() - 1);
    if (thread.path("isResolved").asBoolean(false) || newest.isMissingNode()) {
      return;
    }
    unresolved.add(text(notes));
    String author = newest.path("author").path("login").asString("");
    if (AiLine.opens(newest.path("body").asString("")) || notFromMe(author, me)) {
      ids.add(newest.path("databaseId").asString(""));
    }
  }

  private static String text(JsonNode notes) {
    List<ThreadText.Note> written = new ArrayList<>();
    notes.forEach(note ->
        written.add(
            new ThreadText.Note(
                note.path("author").path("login").asString(""), note.path("body").asString(""))));
    return ThreadText.of(notes.path(0).path("url").asString(""), written);
  }

  static List<String> resolved(List<String> pages) {
    List<String> ids = new ArrayList<>();
    for (String page : pages) {
      threads(JSON.readTree(page))
          .path("nodes")
          .forEach(thread -> {
            if (thread.path("isResolved").asBoolean(false)) {
              thread
                  .path("comments")
                  .path("nodes")
                  .forEach(note -> ids.add(note.path("databaseId").asString("")));
            }
          });
    }
    return ids;
  }

  private static boolean notFromMe(String author, String me) {
    return !(author.equalsIgnoreCase(me) && !me.isBlank());
  }
}
