package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import dev.jagt.orchestrator.port.codehost.review.Reaction;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.ReviewRequest;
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
  public Answer<List<ReviewRequest>> awaitingReview(String project, String remoteUrl) {
    return said(awaiting.getOrDefault(remoteUrl, List.of()));
  }

  @Override
  public Answer<RequestChange> change(String project, String requestUrl) {
    return changes.containsKey(requestUrl) ? said(changes.get(requestUrl)) : none(requestUrl);
  }

  @Override
  public Answer<List<RequestNote>> notes(String project, String requestUrl) {
    return notes.containsKey(requestUrl) ? said(notes.get(requestUrl)) : none(requestUrl);
  }

  @Override
  public Answer<String> post(String project, String requestUrl, NoteDraft draft) {
    posted++;
    return said("note-" + posted);
  }

  @Override
  public Answer<Map<String, Reaction>> reactions(
      String project, String requestUrl, List<String> noteIds) {
    return Answer.unavailable();
  }

  private static <T> Answer<T> said(T facts) {
    return new Answer<>(Optional.of(facts), TokenUsage.NONE);
  }

  private static <T> Answer<T> none(String requestUrl) {
    return Answer.failed(TokenUsage.NONE, "no request at " + requestUrl);
  }
}
