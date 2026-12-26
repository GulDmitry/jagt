package dev.jagt.orchestrator.job.codereview;

import static dev.jagt.orchestrator.job.codereview.TestBotNotesBuilder.botNotes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.NotePoster;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.job.codereview.request.head.SubjectCheckout;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BotAnswersTest {
  private final RequestNotes notes = mock(RequestNotes.class);
  private final ReviewLedger ledger = mock(ReviewLedger.class);
  private final CodeReviewPanel panel = mock(CodeReviewPanel.class);
  private final SubjectCheckout checkout = mock(SubjectCheckout.class);
  private final NotePoster poster = mock(NotePoster.class);
  private final BotAnswers answers = new BotAnswers(notes, ledger, panel, checkout, poster);
  private final Subject subject = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "t1");
  private final RequestLedger nothing = RequestLedger.of(subject.url(), "shop", "t1");

  @Test
  void botThatAnswersFourthTimeGetsNothingPosted() {
    when(notes.notes("shop", subject.url())).thenReturn(botNotes().build());
    when(ledger.request(subject.url()))
        .thenReturn(
            new RequestLedger(
                subject.url(),
                "shop",
                "t1",
                List.of(
                    new LedgerEntry.Posted("T1", "k1"),
                    new LedgerEntry.Posted("T1", "k2"),
                    new LedgerEntry.Posted("T1", "k3"))));

    answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

    verifyNoInteractions(panel, poster, checkout);
  }

  @Test
  void threadWhoseNewestNoteIsTheReviewersOwnGetsNothingPosted() {
    when(notes.notes("shop", subject.url()))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    List.of(
                        RequestNote.defaults()
                            .withId("5")
                            .withThread("T1")
                            .withKind(AuthorKind.BOT),
                        RequestNote.defaults()
                            .withId("6")
                            .withThread("T1")
                            .withKind(AuthorKind.ACTOR))),
                TokenUsage.NONE));
    when(ledger.request(subject.url())).thenReturn(nothing);

    answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

    verifyNoInteractions(panel, poster, checkout);
  }

  @ParameterizedTest
  @CsvSource({"0, 1", "1, 0"})
  void botThreadIsRecordedAsDraftedOnlyOnce(int alreadyDrafted, int recordings) {
    when(ledger.request(subject.url()))
        .thenReturn(
            new RequestLedger(
                subject.url(),
                "shop",
                "t1",
                Collections.nCopies(
                    alreadyDrafted, new LedgerEntry.Drafted("T1", AuthorKind.BOT))));
    when(notes.notes("shop", subject.url())).thenReturn(botNotes().build());
    when(notes.change("shop", subject.url()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "the host refused"));

    answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

    verify(panel, times(recordings))
        .record(subject, List.of(new LedgerEntry.Drafted("T1", AuthorKind.BOT)));
  }

  @Test
  void changeReadThatFailedFaultsTheJobWithTheHostsCause() {
    Answer<RequestChange> failed = Answer.failed(TokenUsage.NONE, "the host refused");
    when(notes.notes("shop", subject.url())).thenReturn(botNotes().build());
    when(notes.change("shop", subject.url())).thenReturn(failed);
    when(ledger.request(subject.url())).thenReturn(nothing);

    JobOutcome outcome = answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

    assertThat(outcome).isEqualTo(JobOutcome.faulted("the host refused"));
  }

  @Test
  void noteReadThatFailedFaultsTheJobWithTheHostsCause() {
    Answer<List<RequestNote>> failed = Answer.failed(TokenUsage.NONE, "the host refused");
    when(notes.notes("shop", subject.url())).thenReturn(failed);
    when(ledger.request(subject.url())).thenReturn(nothing);

    JobOutcome outcome = answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

    assertThat(outcome).isEqualTo(JobOutcome.faulted("the host refused"));
  }

  @Test
  void requestWhoseThirdPartyReadsCostTheCeilingIsNotAnswered() {
    when(ledger.request(subject.url()))
        .thenReturn(
            new RequestLedger(subject.url(), "shop", "t1", List.of(new LedgerEntry.Spent(3.0))));

    answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

    verifyNoInteractions(notes, panel, poster, checkout);
  }
}
