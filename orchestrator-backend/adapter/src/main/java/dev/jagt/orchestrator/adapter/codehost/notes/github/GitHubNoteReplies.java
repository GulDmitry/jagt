package dev.jagt.orchestrator.adapter.codehost.notes.github;

import dev.jagt.orchestrator.adapter.codehost.notes.NoteReads;
import dev.jagt.orchestrator.port.codehost.review.Reaction;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.port.codehost.review.Resolution;
import dev.jagt.orchestrator.port.codehost.review.ReviewRequest;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code gh} prints of a request's notes, read as jagt's own words. */
final class GitHubNoteReplies {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private GitHubNoteReplies() {}

  static String id(String output) {
    return JSON.readTree(output).path("id").asString("");
  }

  static List<ReviewRequest> awaiting(String output) {
    List<ReviewRequest> requests = new ArrayList<>();
    JSON.readTree(output)
        .forEach(request ->
            requests.add(
                ReviewRequest.defaults()
                    .withUrl(request.path("url").asString(""))
                    .withTitle(request.path("title").asString(""))
                    .withAuthor(request.path("author").path("login").asString(""))
                    .withHeadSha(request.path("headRefOid").asString(""))));
    return requests;
  }

  static RequestChange described(String output) {
    JsonNode request = JSON.readTree(output);
    return RequestChange.defaults()
        .withTitle(request.path("title").asString(""))
        .withDescription(request.path("body").asString(""))
        .withBaseBranch(request.path("baseRefName").asString(""))
        .withHeadSha(request.path("headRefOid").asString(""))
        .withState(RequestState.of(request.path("state").asString("")));
  }

  static Reaction tallied(String output) {
    int likes = 0;
    int dislikes = 0;
    for (JsonNode reaction : JSON.readTree(output)) {
      String content = reaction.path("content").asString("");
      likes += "+1".equals(content) ? 1 : 0;
      dislikes += "-1".equals(content) ? 1 : 0;
    }
    return new Reaction(likes, dislikes);
  }

  static List<RequestNote> noted(String output, List<String> bots) {
    JsonNode data = JSON.readTree(output).path("data");
    String me = data.path("viewer").path("login").asString("");
    JsonNode request = data.path("repository").path("pullRequest");
    List<RequestNote> notes = new ArrayList<>();
    request
        .path("comments")
        .path("nodes")
        .forEach(comment ->
            notes.add(
                note(comment, "", GitHubNoteCommands.ISSUE_ID, Resolution.UNKNOWN, me, bots)));
    request
        .path("reviewThreads")
        .path("nodes")
        .forEach(thread -> {
          Resolution resolution =
              thread.path("isResolved").asBoolean(false) ? Resolution.RESOLVED : Resolution.OPEN;
          String id = thread.path("id").asString("");
          thread
              .path("comments")
              .path("nodes")
              .forEach(comment -> notes.add(note(comment, id, "", resolution, me, bots)));
        });
    return notes;
  }

  private static RequestNote note(
      JsonNode comment,
      String thread,
      String idPrefix,
      Resolution resolution,
      String me,
      List<String> bots) {
    String id = idPrefix + comment.path("databaseId").asString("");
    String author = comment.path("author").path("login").asString("");
    boolean bot = "Bot".equals(comment.path("author").path("__typename").asString(""));
    return RequestNote.defaults()
        .withId(id)
        .withThread(thread.isBlank() ? id : thread)
        .withAuthor(author)
        .withKind(NoteReads.kind(author, me, bot, bots))
        .withBody(comment.path("body").asString(""))
        .withPath(comment.path("path").asString(""))
        .withResolution(resolution);
  }
}
