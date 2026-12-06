package dev.jagt.orchestrator.adapter.codehost.notes.gitlab;

import dev.jagt.orchestrator.adapter.codehost.notes.NoteReads;
import dev.jagt.orchestrator.port.codehost.review.Reaction;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.Resolution;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code glab} prints of a request's discussions and awards, read as jagt's own words. */
final class GitLabDiscussionReplies {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private GitLabDiscussionReplies() {}

  static JsonNode diffRefs(String output) {
    return JSON.readTree(output).path("diff_refs");
  }

  static String id(String output) {
    return JSON.readTree(output).path("id").asString("");
  }

  static String firstNoteId(String output) {
    return JSON.readTree(output).path("notes").path(0).path("id").asString("");
  }

  static String discussionOf(String output, String noteId) {
    for (JsonNode discussion : JSON.readTree(output)) {
      for (JsonNode note : discussion.path("notes")) {
        if (note.path("id").asString("").equals(noteId)) {
          return discussion.path("id").asString("");
        }
      }
    }
    return "";
  }

  static Reaction tallied(String output) {
    int likes = 0;
    int dislikes = 0;
    for (JsonNode award : JSON.readTree(output)) {
      String name = award.path("name").asString("");
      likes += "thumbsup".equals(name) ? 1 : 0;
      dislikes += "thumbsdown".equals(name) ? 1 : 0;
    }
    return new Reaction(likes, dislikes);
  }

  static List<RequestNote> noted(String output, String me, List<String> bots) {
    List<RequestNote> notes = new ArrayList<>();
    JSON.readTree(output)
        .forEach(discussion ->
            discussion
                .path("notes")
                .forEach(note -> {
                  if (!note.path("system").asBoolean(false)) {
                    notes.add(note(note, discussion.path("id").asString(""), me, bots));
                  }
                }));
    return notes;
  }

  private static RequestNote note(JsonNode note, String thread, String me, List<String> bots) {
    String author = note.path("author").path("username").asString("");
    return RequestNote.defaults()
        .withId(note.path("id").asString(""))
        .withThread(thread)
        .withAuthor(author)
        .withKind(
            NoteReads.kind(author, me, note.path("author").path("bot").asBoolean(false), bots))
        .withBody(note.path("body").asString(""))
        .withPath(note.path("position").path("new_path").asString(""))
        .withResolution(resolution(note));
  }

  private static Resolution resolution(JsonNode note) {
    if (!note.path("resolvable").asBoolean(false)) {
      return Resolution.UNKNOWN;
    }
    return note.path("resolved").asBoolean(false) ? Resolution.RESOLVED : Resolution.OPEN;
  }
}
