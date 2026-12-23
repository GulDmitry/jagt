package dev.jagt.orchestrator.job.codereview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.NotePoster;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.job.codereview.request.SubjectCheckout;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.port.codehost.review.NoteAnchor;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

class CodeReviewRoundTest {

  private final RequestNotes notes = mock(RequestNotes.class);
  private final ReviewLedger ledger = mock(ReviewLedger.class);
  private final CodeReviewPanel panel = mock(CodeReviewPanel.class);
  private final SubjectCheckout checkout = mock(SubjectCheckout.class);
  private final NotePoster poster = mock(NotePoster.class);
  private final CodeReviewRound round = new CodeReviewRound(notes, ledger, panel, checkout, poster);
  private final Subject other = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "");
  private final RequestLedger nothing = RequestLedger.of(other.url(), "shop", "");
  private final RequestLedger fourReviews =
      new RequestLedger(
          other.url(),
          "shop",
          "",
          List.of(
              new LedgerEntry.Read("a", LedgerEntry.Read.Coverage.REVIEWED),
              new LedgerEntry.Read("b", LedgerEntry.Read.Coverage.REVIEWED),
              new LedgerEntry.Read("c", LedgerEntry.Read.Coverage.REVIEWED),
              new LedgerEntry.Read("d", LedgerEntry.Read.Coverage.REVIEWED)));

  @Nested
  class RequestSelection {
    @Test
    void requestOfAnotherPersonIsNotReadAndNoModelAskedWhenPostingOthersIsOff() {
      round.run(other, Settings.defaults(), "");

      verifyNoInteractions(notes, panel, checkout, poster);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void requestOfJagtTaskIsNeverReadNorNotedWhateverTheSettings(boolean postOthers) {
      Subject own = new Subject("shop", "https://h/a/b/8", "git@h:a/b.git", "ABC-42");

      round.run(own, new Settings(true, postOthers, 5000, 2.55), "");

      verifyNoInteractions(ledger, notes, panel, checkout, poster);
    }

    @Test
    void headAlreadyReviewedIsNotReadAgain() {
      when(ledger.request(other.url()))
          .thenReturn(
              new RequestLedger(
                  other.url(),
                  "shop",
                  "",
                  List.of(new LedgerEntry.Read("e", LedgerEntry.Read.Coverage.REVIEWED))));
      when(notes.change("shop", other.url()))
          .thenReturn(
              new Answer<>(
                  Optional.of(RequestChange.defaults().withHeadSha("e")), TokenUsage.NONE));

      round.run(other, new Settings(true, true, 5000, 2.55), "");

      verifyNoInteractions(checkout, panel);
    }

    @Test
    void headWhoseReadFailedIsNotReadAgainWhileItIsUnchanged() {
      when(ledger.request(other.url()))
          .thenReturn(
              new RequestLedger(
                  other.url(),
                  "shop",
                  "",
                  List.of(new LedgerEntry.Failed("e", "the model timed out"))));
      when(notes.change("shop", other.url()))
          .thenReturn(
              new Answer<>(
                  Optional.of(RequestChange.defaults().withHeadSha("e")), TokenUsage.NONE));

      round.run(other, new Settings(true, true, 5000, 2.55), "");

      verifyNoInteractions(checkout, panel);
    }

    @Test
    void thirdPartyRequestWhoseReadsCostTheCeilingAsksNoModel() {
      when(ledger.request(other.url()))
          .thenReturn(
              new RequestLedger(other.url(), "shop", "", List.of(new LedgerEntry.Spent(2.6))));

      round.run(other, new Settings(true, true, 5000, 2.55), "");

      verifyNoInteractions(notes, checkout, panel, poster);
    }
  }

  @Nested
  class ReviewSizeLimits {
    @Test
    void newHeadOfA1200LineRequestWithFourReviewsIsNotReviewedAgain() {
      when(ledger.request(other.url())).thenReturn(fourReviews);
      when(notes.change("shop", other.url()))
          .thenReturn(
              new Answer<>(
                  Optional.of(
                      RequestChange.defaults().withHeadSha("e").withDiff("+x\n".repeat(1200))),
                  TokenUsage.NONE));

      round.run(other, new Settings(true, true, 5000, 2.55), "");

      verifyNoInteractions(checkout, panel);
    }

    @Test
    void newHeadOfA2000LineRequestWithFourReviewsIsStillReviewed() {
      when(ledger.request(other.url())).thenReturn(fourReviews);
      when(notes.change("shop", other.url()))
          .thenReturn(
              new Answer<>(
                  Optional.of(
                      RequestChange.defaults().withHeadSha("e").withDiff("+x\n".repeat(2000))),
                  TokenUsage.NONE));
      when(checkout.open(any(), any())).thenReturn(Optional.empty());

      round.run(other, new Settings(true, true, 5000, 2.55), "");

      verify(checkout).open(other, "e");
    }

    @Test
    void diffPastTheLimitIsSkippedAndItsHeadCountsAsRead() {
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url()))
          .thenReturn(
              new Answer<>(
                  Optional.of(RequestChange.defaults().withHeadSha("e").withDiff("+x\n+y\n+z\n")),
                  TokenUsage.NONE));

      round.run(other, new Settings(true, true, 2, 2.55), "");

      verify(panel)
          .record(other, List.of(new LedgerEntry.Read("e", LedgerEntry.Read.Coverage.SKIPPED)));
      verifyNoInteractions(checkout);
      assertThat(CodeReviewRound.allowed(RequestChange.defaults().withDiff("+x\n"))).isEqualTo(2);
    }
  }

  @Nested
  class JudgementPosting {
    @Test
    void changeReadThatFailedIsHandedToThePanelAsTheJobsFailure() {
      when(ledger.request(other.url())).thenReturn(nothing);
      Answer<RequestChange> failed = Answer.failed(TokenUsage.NONE, "the host refused");
      when(notes.change("shop", other.url())).thenReturn(failed);

      round.run(other, new Settings(true, true, 5000, 2.55), "");

      verify(panel).unread(failed);
    }

    @Test
    void mergedRequestDropsItsJudgementUnreadAndUnposted() {
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url()))
          .thenReturn(
              new Answer<>(
                  Optional.of(
                      RequestChange.defaults().withHeadSha("e").withState(RequestState.MERGED)),
                  TokenUsage.NONE));

      round.run(other, new Settings(true, true, 5000, 2.55), "");

      verifyNoInteractions(checkout, panel, poster);
    }

    @Test
    void closedRequestDropsItsJudgementUnreadAndUnposted() {
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url()))
          .thenReturn(
              new Answer<>(
                  Optional.of(
                      RequestChange.defaults().withHeadSha("e").withState(RequestState.CLOSED)),
                  TokenUsage.NONE));

      round.run(other, new Settings(true, true, 5000, 2.55), "");

      verifyNoInteractions(checkout, panel, poster);
    }

    @Test
    void readThatFailedLeavesAFailedEntryForTheHead() {
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url()))
          .thenReturn(
              new Answer<>(
                  Optional.of(RequestChange.defaults().withHeadSha("e").withDiff("+x\n")),
                  TokenUsage.NONE));
      try (var open = new SubjectCheckout.Open(java.nio.file.Path.of("/c"), () -> {})) {
        when(checkout.open(any(), any())).thenReturn(Optional.of(open));
        when(panel.review(any(), any(), any(), any()))
            .thenReturn(RoundReviewer.Judgement.failed("the model timed out"));

        round.run(other, new Settings(true, true, 5000, 2.55), "");

        verify(panel).record(other, List.of(new LedgerEntry.Failed("e", "the model timed out")));
      }
    }

    @Test
    void findingNamingFileAndLineIsPostedOnThatLineAndTheHeadIsRead() {
      String diff =
          "--- a/A.java\n+++ b/A.java\n@@ -1,2 +10,3 @@\n keep\n+int x = null;\n+int y = 2;\n";
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url()))
          .thenReturn(
              new Answer<>(
                  Optional.of(RequestChange.defaults().withHeadSha("e").withDiff(diff)),
                  TokenUsage.NONE));
      try (var open = new SubjectCheckout.Open(java.nio.file.Path.of("/c"), () -> {})) {
        when(checkout.open(any(), any())).thenReturn(Optional.of(open));
        when(panel.review(any(), any(), any(), any()))
            .thenReturn(
                new RoundReviewer.Judgement(
                    "",
                    Verdict.NOT_READY,
                    List.of(
                        new RoundReviewer.Finding(
                            "A.java", "null here", "p", "wrong", "int x = null;", "npe")),
                    "",
                    List.of(),
                    "",
                    Press.NONE));
        when(poster.post(any(), any()))
            .thenReturn(
                new NotePoster.Posting(
                    NotePoster.Outcome.POSTED, List.of(new LedgerEntry.Posted("t", "k"))));

        round.run(other, new Settings(true, true, 5000, 2.55), "");

        ArgumentCaptor<NotePoster.Note> note = ArgumentCaptor.captor();
        verify(poster).post(any(), note.capture());
        assertThat(note.getValue().anchor()).isEqualTo(new NoteAnchor("A.java", 11, "e"));
        assertThat(note.getValue().replyTo()).isEmpty();
        verify(panel).record(other, List.of(new LedgerEntry.Posted("t", "k")));
        verify(panel)
            .record(other, List.of(new LedgerEntry.Read("e", LedgerEntry.Read.Coverage.REVIEWED)));
      }
    }
  }
}
