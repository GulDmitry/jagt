package dev.jagt.orchestrator.job.codereview.signals;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewSubjects;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Set;

record ReviewSignalsWorldModel(
    ReviewLedger ledger, ReviewSubjects subjects, RequestNotes notes, ReviewSignalsJob job) {

  static ReviewSignalsWorldModel of(SignalRecorder recorder) {
    final ReviewLedger ledger = mock(ReviewLedger.class);
    final ReviewSubjects subjects = mock(ReviewSubjects.class);
    final RequestNotes notes = mock(RequestNotes.class);
    when(notes.change(anyString(), anyString()))
        .thenReturn(Billed.read(RequestChange.defaults(), TokenUsage.NONE));
    return new ReviewSignalsWorldModel(
        ledger, subjects, notes, new ReviewSignalsJob(ledger, subjects, notes, recorder));
  }

  RequestLedger row() {
    return RequestLedger.of("https://h/a/b/7", "shop", "");
  }

  RequestNote ours() {
    return RequestNote.defaults()
        .withId("5")
        .withKind(AuthorKind.ACTOR)
        .withBody("AI <!-- jagt-review:k1 -->");
  }

  Billed<List<RequestNote>> noNotes() {
    return Billed.read(List.of(), TokenUsage.NONE);
  }

  Billed<List<RequestNote>> onlyOurs() {
    return Billed.read(List.of(ours()), TokenUsage.NONE);
  }

  void ledgerHolds(RequestLedger... held) {
    when(ledger.requests()).thenReturn(List.of(held));
  }

  void listsNothing() {
    when(subjects.list()).thenReturn(new ReviewSubjects.Listing(List.of(), Set.of()));
  }

  void holdsRowTheHostDoesNotList() {
    when(ledger.requests()).thenReturn(List.of(row()));
    listsNothing();
  }

  void listsSubjects(Subject... listed) {
    when(subjects.list()).thenReturn(new ReviewSubjects.Listing(List.of(listed), Set.of()));
  }

  void notesAre(String url, Billed<List<RequestNote>> answer) {
    when(notes.notes("shop", url)).thenReturn(answer);
  }
}
