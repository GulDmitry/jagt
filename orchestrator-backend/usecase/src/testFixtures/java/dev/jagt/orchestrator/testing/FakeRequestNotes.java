package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import dev.jagt.orchestrator.port.codehost.review.Reaction;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.ReviewRequest;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FakeRequestNotes implements RequestNotes {

  private final Map<String, List<ReviewRequest>> awaiting = new HashMap<>();
  private final Map<String, RequestChange> changes = new HashMap<>();
  private final Map<String, List<RequestNote>> notes = new HashMap<>();
  private int posted;

  public FakeRequestNotes withAwaiting(String remoteUrl, List<ReviewRequest> requests) {
    awaiting.put(remoteUrl, requests);
    return this;
  }

  public FakeRequestNotes withRequest(
      String requestUrl, RequestChange change, List<RequestNote> requestNotes) {
    changes.put(requestUrl, change);
    notes.put(requestUrl, requestNotes);
    return this;
  }

  @Override
  public Billed<List<ReviewRequest>> awaitingReview(String project, String remoteUrl) {
    return Billed.read(awaiting.getOrDefault(remoteUrl, List.of()), TokenUsage.NONE);
  }

  @Override
  public Billed<RequestChange> change(String project, String requestUrl) {
    return changes.containsKey(requestUrl)
        ? Billed.read(changes.get(requestUrl), TokenUsage.NONE)
        : none(requestUrl);
  }

  @Override
  public Billed<List<RequestNote>> notes(String project, String requestUrl) {
    return notes.containsKey(requestUrl)
        ? Billed.read(notes.get(requestUrl), TokenUsage.NONE)
        : none(requestUrl);
  }

  @Override
  public Answer<String> post(String project, String requestUrl, NoteDraft draft) {
    posted++;
    return new Answer<>(Optional.of("note-" + posted), TokenUsage.NONE);
  }

  @Override
  public Billed<Map<String, Reaction>> reactions(
      String project, String requestUrl, List<String> noteIds) {
    return new Billed<>(new Reading.Gone<>(), TokenUsage.NONE, "", 0);
  }

  private static <T> Billed<T> none(String requestUrl) {
    return new Billed<>(
        new Reading.Unreadable<>(Observation.Cause.FAILED),
        TokenUsage.NONE,
        "no request at " + requestUrl,
        0);
  }
}
