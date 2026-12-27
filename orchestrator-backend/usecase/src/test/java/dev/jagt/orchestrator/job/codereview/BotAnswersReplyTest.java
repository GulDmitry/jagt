package dev.jagt.orchestrator.job.codereview;

import static dev.jagt.orchestrator.job.codereview.TestBotNotesBuilder.botNotes;
import static dev.jagt.orchestrator.job.codereview.TestChangeAnswerBuilder.changeAnswer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.NotePoster;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.job.codereview.request.head.SubjectCheckout;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BotAnswersReplyTest {

  private final Subject subject = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "t1");
  private final NotePoster poster = mock(NotePoster.class);
  private final SubjectCheckout checkout = mock(SubjectCheckout.class);
  private final CodeReviewPanel panel = mock(CodeReviewPanel.class);
  private final ReviewLedger ledger = mock(ReviewLedger.class);
  private final RequestNotes notes = mock(RequestNotes.class);
  private final BotAnswers answers = new BotAnswers(notes, ledger, panel, checkout, poster);
  private final SubjectCheckout.Open open = new SubjectCheckout.Open(Path.of("/co"), () -> {});
  private final Finding answer =
      new Finding("A.java", "kept on purpose", "", "noise", "close()", "resource");

  @BeforeEach
  void setUp() {
    when(ledger.request(subject.url()))
        .thenReturn(
            new RequestLedger(
                subject.url(),
                "shop",
                "t1",
                List.of(new LedgerEntry.Drafted("T1", AuthorKind.BOT))));
    when(notes.notes("shop", subject.url())).thenReturn(botNotes().build());
    when(notes.change("shop", subject.url())).thenReturn(changeAnswer().build());
  }

  @Test
  void answersNothingWhereTheHeadCannotBeCheckedOut() {
    when(checkout.open(subject, "e")).thenReturn(Optional.empty());

    JobOutcome outcome = answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

    assertThat(outcome).isEqualTo(JobOutcome.ran());
    verify(panel, never()).answer(any(), any(), any(), anyString());
  }

  @Test
  void faultsTheJobAndLogsTheCauseWhereTheReaderFailed() {
    when(checkout.open(subject, "e")).thenReturn(Optional.of(open));
    when(panel.answer(any(), any(), any(), anyString()))
        .thenReturn(Judgement.failed("model unreachable"));

    try (FakeLogCapture log = new FakeLogCapture(BotAnswers.class)) {
      JobOutcome outcome = answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

      assertThat(outcome).isEqualTo(JobOutcome.faulted("model unreachable"));
      assertThat(log.events())
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs().toString()).contains("model unreachable"));
    }
    verify(poster, never()).post(any(), any());
  }

  @Test
  void postsNothingAndLogsNoAnswerWhereTheReaderFoundNoFinding() {
    when(checkout.open(subject, "e")).thenReturn(Optional.of(open));
    when(panel.answer(any(), any(), any(), anyString()))
        .thenReturn(new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE));

    try (FakeLogCapture log = new FakeLogCapture(BotAnswers.class)) {
      JobOutcome outcome = answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

      assertThat(outcome).isEqualTo(JobOutcome.ran());
      assertThat(log.events())
          .singleElement()
          .satisfies(
              event -> assertThat(event.getKeyValuePairs().toString()).contains("no answer"));
    }
    verify(poster, never()).post(any(), any());
  }

  @Test
  void recordsWhatThePostingLeftInTheLedger() {
    List<LedgerEntry> entries = List.of(new LedgerEntry.Posted("T1", "k1"));
    when(checkout.open(subject, "e")).thenReturn(Optional.of(open));
    when(panel.answer(any(), any(), any(), anyString()))
        .thenReturn(
            new Judgement("", Verdict.READY, List.of(answer), "", List.of(), "", Press.NONE));
    when(poster.post(any(), any()))
        .thenReturn(new NotePoster.Posting(NotePoster.Outcome.POSTED, entries));

    JobOutcome outcome = answers.answer(subject, CodeReviewSettings.Settings.defaults(), "");

    assertThat(outcome).isEqualTo(JobOutcome.ran());
    verify(panel).record(subject, entries);
  }
}
