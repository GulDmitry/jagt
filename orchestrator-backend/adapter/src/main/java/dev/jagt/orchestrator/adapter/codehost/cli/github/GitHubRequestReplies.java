package dev.jagt.orchestrator.adapter.codehost.cli.github;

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

  static List<String> unresolved(String output) {
    JsonNode data = JSON.readTree(output).path("data");
    String me = data.path("viewer").path("login").asString("");
    List<String> ids = new ArrayList<>();
    data.path("repository")
        .path("pullRequest")
        .path("reviewThreads")
        .path("nodes")
        .forEach(thread -> {
          JsonNode newest = thread.path("comments").path("nodes").path(0);
          String author = newest.path("author").path("login").asString("");
          if (!thread.path("isResolved").asBoolean(false)
              && !newest.isMissingNode()
              && (AiLine.opens(newest.path("body").asString("")) || notFromMe(author, me))) {
            ids.add(newest.path("databaseId").asString(""));
          }
        });
    return ids;
  }

  private static boolean notFromMe(String author, String me) {
    return !(author.equalsIgnoreCase(me) && !me.isBlank());
  }
}
