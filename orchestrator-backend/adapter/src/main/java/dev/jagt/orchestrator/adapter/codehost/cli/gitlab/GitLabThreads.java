package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import dev.jagt.orchestrator.adapter.codehost.cli.ThreadText;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.task.review.AiLine;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code glab} prints of a request's discussions, read as its unresolved threads. */
final class GitLabThreads {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private GitLabThreads() {}

  static int size(String page) {
    return JSON.readTree(page).size();
  }

  static OpenThreads of(List<String> pages, String me, String requestUrl) {
    String request = requestUrl.strip().replaceFirst("#.*$", "");
    List<String> ids = new ArrayList<>();
    List<String> unresolved = new ArrayList<>();
    for (String page : pages) {
      JSON.readTree(page)
          .forEach(discussion -> collectOpen(ids, unresolved, discussion, me, request));
    }
    return OpenThreads.of(ids, unresolved, me);
  }

  private static void collectOpen(
      List<String> ids, List<String> unresolved, JsonNode discussion, String me, String request) {
    JsonNode notes = discussion.path("notes");
    boolean open = false;
    for (JsonNode note : notes) {
      open |= note.path("resolvable").asBoolean(false) && !note.path("resolved").asBoolean(false);
    }
    JsonNode newest = notes.path(notes.size() - 1);
    String author = newest.path("author").path("username").asString("");
    boolean mine = author.equalsIgnoreCase(me) && !me.isBlank();
    boolean opening = notes.size() == 1 && AiLine.opens(newest.path("body").asString(""));
    if (open) {
      unresolved.add(text(notes, request));
    }
    if (open && (opening || !mine)) {
      ids.add(newest.path("id").asString(""));
    }
  }

  private static String text(JsonNode notes, String request) {
    List<ThreadText.Note> written = new ArrayList<>();
    for (JsonNode note : notes) {
      if (!note.path("system").asBoolean(false)) {
        written.add(
            new ThreadText.Note(
                note.path("author").path("username").asString(""), note.path("body").asString("")));
      }
    }
    return ThreadText.of(request + "#note_" + notes.path(0).path("id").asString(""), written);
  }
}
