package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import dev.jagt.orchestrator.task.review.AiLine;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code glab} prints of a request, read as jagt's own words. */
final class GitLabRequestReplies {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private GitLabRequestReplies() {}

  static String firstUrl(String output) {
    return JSON.readTree(output).path(0).path("web_url").asString("");
  }

  static String createdUrl(String output) {
    return JSON.readTree(output).path("web_url").asString("");
  }

  static String username(String output) {
    return JSON.readTree(output).path("username").asString("");
  }

  static List<String> unresolved(String output, String me) {
    List<String> ids = new ArrayList<>();
    JSON.readTree(output).forEach(discussion -> collectOpen(ids, discussion, me));
    return ids;
  }

  static List<String> resolved(String output) {
    List<String> ids = new ArrayList<>();
    JSON.readTree(output).forEach(discussion -> collectResolved(ids, discussion));
    return ids;
  }

  static String requestState(String output) {
    JsonNode request = JSON.readTree(output);
    JsonNode pipeline = request.path("head_pipeline");
    return String.join(
        " ",
        request.path("state").asString(""),
        request.path("updated_at").asString(""),
        request.path("sha").asString(""),
        request.path("user_notes_count").asString(""),
        pipeline.path("id").asString(""),
        pipeline.path("status").asString(""));
  }

  static String approvers(String output) {
    StringBuilder approvers = new StringBuilder(" approved by");
    JSON.readTree(output)
        .path("approved_by")
        .forEach(approval ->
            approvers.append(' ').append(approval.path("user").path("username").asString("")));
    return approvers.toString();
  }

  private static void collectResolved(List<String> ids, JsonNode discussion) {
    JsonNode notes = discussion.path("notes");
    boolean resolvable = false;
    boolean open = false;
    for (JsonNode note : notes) {
      boolean noteResolvable = note.path("resolvable").asBoolean(false);
      resolvable |= noteResolvable;
      open |= noteResolvable && !note.path("resolved").asBoolean(false);
    }
    if (resolvable && !open) {
      notes.forEach(note -> ids.add(note.path("id").asString("")));
    }
  }

  private static void collectOpen(List<String> ids, JsonNode discussion, String me) {
    JsonNode notes = discussion.path("notes");
    boolean open = false;
    for (JsonNode note : notes) {
      open |= note.path("resolvable").asBoolean(false) && !note.path("resolved").asBoolean(false);
    }
    JsonNode newest = notes.path(notes.size() - 1);
    String author = newest.path("author").path("username").asString("");
    boolean mine = author.equalsIgnoreCase(me) && !me.isBlank();
    boolean opening = notes.size() == 1 && AiLine.opens(newest.path("body").asString(""));
    if (open && (opening || !mine)) {
      ids.add(newest.path("id").asString(""));
    }
  }
}
