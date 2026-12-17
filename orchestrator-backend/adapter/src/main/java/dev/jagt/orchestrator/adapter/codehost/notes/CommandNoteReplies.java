package dev.jagt.orchestrator.adapter.codehost.notes;

import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.port.codehost.review.Resolution;
import dev.jagt.orchestrator.port.codehost.review.ReviewRequest;
import java.util.List;
import java.util.stream.StreamSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What the project's own commands print of a request's notes, read as jagt's own words. */
final class CommandNoteReplies {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private CommandNoteReplies() {}

  static List<ReviewRequest> awaiting(String output) {
    return StreamSupport.stream(JSON.readTree(output).spliterator(), false)
        .map(request ->
            new ReviewRequest(
                request.path("url").asString(""),
                request.path("title").asString(""),
                request.path("author").asString(""),
                request.path("headSha").asString("")))
        .toList();
  }

  static List<RequestNote> noted(String output, List<String> bots) {
    return StreamSupport.stream(JSON.readTree(output).spliterator(), false)
        .map(note -> noteOf(note, bots))
        .toList();
  }

  static RequestChange described(String output) {
    JsonNode change = JSON.readTree(output);
    return RequestChange.defaults()
        .withTitle(change.path("title").asString(""))
        .withDescription(change.path("description").asString(""))
        .withBaseBranch(change.path("baseBranch").asString(""))
        .withHeadSha(change.path("headSha").asString(""))
        .withDiff(change.path("diff").asString(""))
        .withState(RequestState.of(change.path("state").asString("")));
  }

  private static RequestNote noteOf(JsonNode note, List<String> bots) {
    String id = note.path("id").asString("");
    String author = note.path("author").asString("");
    Resolution resolution =
        note.has("resolved")
            ? (note.path("resolved").asBoolean(false) ? Resolution.RESOLVED : Resolution.OPEN)
            : Resolution.UNKNOWN;
    return RequestNote.defaults()
        .withId(id)
        .withThread(note.path("thread").asString(id))
        .withAuthor(author)
        .withKind(
            note.path("mine").asBoolean(false)
                ? AuthorKind.ACTOR
                : NoteReads.kind(author, "", note.path("bot").asBoolean(false), bots))
        .withBody(note.path("body").asString(""))
        .withPath(note.path("path").asString(""))
        .withResolution(resolution);
  }
}
