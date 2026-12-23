package dev.jagt.orchestrator.job.codereview.signals;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewSubjects;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.util.List;
import java.util.Optional;
import java.util.Set;

record ReviewSignalsWorldModel(
    ReviewLedger ledger,
    ReviewSubjects subjects,
    RequestNotes notes,
    FakeJobFaults faults,
    ReviewSignalsJob job) {

  static ReviewSignalsWorldModel of(SignalRecorder recorder) {
    final ReviewLedger ledger = mock(ReviewLedger.class);
    final ReviewSubjects subjects = mock(ReviewSubjects.class);
    final RequestNotes notes = mock(RequestNotes.class);
    final FakeJobFaults faults = new FakeJobFaults();
    when(notes.change(anyString(), anyString()))
        .thenReturn(new Answer<>(Optional.of(RequestChange.defaults()), TokenUsage.NONE));
    return new ReviewSignalsWorldModel(
        ledger,
        subjects,
        notes,
        faults,
        new ReviewSignalsJob(ledger, subjects, notes, recorder, faults));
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

  Answer<List<RequestNote>> noNotes() {
    return new Answer<>(Optional.of(List.of()), TokenUsage.NONE);
  }

  Answer<List<RequestNote>> onlyOurs() {
    return new Answer<>(Optional.of(List.of(ours())), TokenUsage.NONE);
  }

  void ledgerHolds(RequestLedger... held) {
    when(ledger.requests()).thenReturn(List.of(held));
  }

  void listsNothing() {
    when(subjects.list()).thenReturn(new ReviewSubjects.Listing(List.of(), Set.of()));
  }

  void listsSubjects(Subject... listed) {
    when(subjects.list()).thenReturn(new ReviewSubjects.Listing(List.of(listed), Set.of()));
  }

  void notesAre(String url, Answer<List<RequestNote>> answer) {
    when(notes.notes("shop", url)).thenReturn(answer);
  }
}
