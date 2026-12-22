package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import dev.jagt.orchestrator.adapter.codehost.cli.ThreadText;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.AiLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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

  /**
   * The open threads awaiting an answer and the head commit as one round; unread where the pages
   * stop short of the discussions the request holds or a thread names no id.
   */
  static RoundIds roundIds(List<String> pages, boolean capped, String me, Optional<HostId> head) {
    if (capped) {
      return RoundIds.unread(Observation.Cause.CAPPED);
    }
    List<JsonNode> open =
        pages.stream()
            .flatMap(page -> JSON.readTree(page).valueStream())
            .filter(discussion -> awaiting(discussion.path("notes"), me))
            .toList();
    List<RoundIds.OpenThread> threads =
        open.stream().map(GitLabThreads::openThread).flatMap(Optional::stream).toList();
    return threads.size() < open.size()
        ? RoundIds.unread(Observation.Cause.UNPARSED)
        : new RoundIds.Read(threads, head, List.of());
  }

  private static Optional<RoundIds.OpenThread> openThread(JsonNode discussion) {
    JsonNode notes = discussion.path("notes");
    String thread = discussion.path("id").asString("");
    String note = notes.path(notes.size() - 1).path("id").asString("");
    return thread.isBlank() || note.isBlank()
        ? Optional.empty()
        : Optional.of(new RoundIds.OpenThread(new HostId(thread), new HostId(note)));
  }

  private static void collectOpen(
      List<String> ids, List<String> unresolved, JsonNode discussion, String me, String request) {
    JsonNode notes = discussion.path("notes");
    if (isOpen(notes)) {
      unresolved.add(text(notes, request));
    }
    if (awaiting(notes, me)) {
      ids.add(notes.path(notes.size() - 1).path("id").asString(""));
    }
  }

  private static boolean isOpen(JsonNode notes) {
    boolean open = false;
    for (JsonNode note : notes) {
      open |= note.path("resolvable").asBoolean(false) && !note.path("resolved").asBoolean(false);
    }
    return open;
  }

  private static boolean awaiting(JsonNode notes, String me) {
    JsonNode newest = notes.path(notes.size() - 1);
    String author = newest.path("author").path("username").asString("");
    boolean mine = author.equalsIgnoreCase(me) && !me.isBlank();
    boolean opening = notes.size() == 1 && AiLine.opens(newest.path("body").asString(""));
    return isOpen(notes) && (opening || !mine);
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
