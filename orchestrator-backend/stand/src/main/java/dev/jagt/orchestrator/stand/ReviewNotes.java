package dev.jagt.orchestrator.stand;

import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

public final class ReviewNotes {

  private final JsonFolder folder;
  private final PullRequests pulls;

  ReviewNotes(JsonFolder folder, PullRequests pulls) {
    this.folder = folder;
    this.pulls = pulls;
  }

  public ObjectNode addNote(
      int pull, String author, String kind, String body, String path, int parent) {
    synchronized (pulls) {
      pulls.pull(pull);
      int id = allNotes().size() + 1;
      String thread = path.isBlank() ? "" : "T" + id;
      if (parent != 0) {
        thread = note(parent).path("thread").asString();
      }
      ObjectNode note = folder.object();
      note.put("id", id).put("pull", pull).put("author", author).put("kind", kind);
      note.put("body", body).put("path", path).put("at", StandClock.now().toString());
      note.put("thread", thread).put("resolved", false).put("likes", 0).put("dislikes", 0);
      folder.write(id + ".json", note);
      return note;
    }
  }

  public ObjectNode note(int id) {
    synchronized (pulls) {
      String file = id + ".json";
      if (!folder.exists(file)) {
        throw new StandFailure("no note " + id);
      }
      return folder.read(file);
    }
  }

  public List<JsonNode> allNotes() {
    synchronized (pulls) {
      return folder.readAllById();
    }
  }

  public List<JsonNode> forPull(int pull) {
    synchronized (pulls) {
      return allNotes().stream().filter(note -> note.path("pull").asInt() == pull).toList();
    }
  }

  public ObjectNode react(int id, int likes, int dislikes) {
    synchronized (pulls) {
      ObjectNode note = note(id).put("likes", likes).put("dislikes", dislikes);
      folder.write(id + ".json", note);
      return note;
    }
  }
}
