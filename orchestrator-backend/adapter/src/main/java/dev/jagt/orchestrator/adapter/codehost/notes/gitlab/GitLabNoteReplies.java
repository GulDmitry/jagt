package dev.jagt.orchestrator.adapter.codehost.notes.gitlab;

import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.port.codehost.review.ReviewRequest;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code glab} prints of the account and the requests, read as jagt's own words. */
final class GitLabNoteReplies {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private GitLabNoteReplies() {}

  static String username(String output) {
    return JSON.readTree(output).path("username").asString("");
  }

  static List<ReviewRequest> awaiting(String output, String me) {
    List<ReviewRequest> requests = new ArrayList<>();
    JSON.readTree(output).forEach(request -> addAwaiting(requests, request, me));
    return requests;
  }

  static RequestChange described(String output) {
    JsonNode request = JSON.readTree(output);
    return RequestChange.defaults()
        .withTitle(request.path("title").asString(""))
        .withDescription(request.path("description").asString(""))
        .withBaseBranch(request.path("target_branch").asString(""))
        .withHeadSha(request.path("sha").asString(""))
        .withState(RequestState.of(request.path("state").asString("")));
  }

  static String diff(String output) {
    StringBuilder diff = new StringBuilder();
    JSON.readTree(output)
        .path("changes")
        .forEach(change ->
            diff.append("--- a/")
                .append(change.path("old_path").asString(""))
                .append("\n+++ b/")
                .append(change.path("new_path").asString(""))
                .append('\n')
                .append(change.path("diff").asString("")));
    return diff.toString();
  }

  private static void addAwaiting(List<ReviewRequest> requests, JsonNode request, String me) {
    String author = request.path("author").path("username").asString("");
    if (!author.equalsIgnoreCase(me)) {
      requests.add(
          ReviewRequest.defaults()
              .withUrl(request.path("web_url").asString(""))
              .withTitle(request.path("title").asString(""))
              .withAuthor(author)
              .withHeadSha(request.path("sha").asString("")));
    }
  }
}
