package dev.jagt.orchestrator.job.codereview;

import static dev.jagt.orchestrator.job.codereview.TestChangeAnswerBuilder.changeAnswer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.port.codehost.review.NoteAnchor;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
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

      round.run(own, new Settings(true, postOthers, 5000, 2.55, false), "");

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
      when(notes.change("shop", other.url())).thenReturn(changeAnswer().build());

      round.run(other, new Settings(true, true, 5000, 2.55, false), "");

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
      when(notes.change("shop", other.url())).thenReturn(changeAnswer().build());

      round.run(other, new Settings(true, true, 5000, 2.55, false), "");

      verifyNoInteractions(checkout, panel);
    }

    @Test
    void thirdPartyRequestWhoseReadsCostTheCeilingAsksNoModel() {
      when(ledger.request(other.url()))
          .thenReturn(
              new RequestLedger(other.url(), "shop", "", List.of(new LedgerEntry.Spent(2.6))));

      round.run(other, new Settings(true, true, 5000, 2.55, false), "");

      verifyNoInteractions(notes, checkout, panel, poster);
    }
  }

  @Nested
  class ReviewSizeLimits {
    @Test
    void newHeadOfA1200LineRequestWithFourReviewsIsNotReviewedAgain() {
      when(ledger.request(other.url())).thenReturn(fourReviews);
      when(notes.change("shop", other.url()))
          .thenReturn(changeAnswer().withDiff("+x\n".repeat(1200)).build());

      round.run(other, new Settings(true, true, 5000, 2.55, false), "");

      verifyNoInteractions(checkout, panel);
    }

    @Test
    void newHeadOfA2000LineRequestWithFourReviewsIsStillReviewed() {
      when(ledger.request(other.url())).thenReturn(fourReviews);
      when(notes.change("shop", other.url()))
          .thenReturn(changeAnswer().withDiff("+x\n".repeat(2000)).build());
      when(checkout.open(any(), any())).thenReturn(Optional.empty());

      round.run(other, new Settings(true, true, 5000, 2.55, false), "");

      verify(checkout).open(other, "e");
    }

    @Test
    void diffPastTheLimitIsSkippedAndItsHeadCountsAsRead() {
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url()))
          .thenReturn(changeAnswer().withDiff("+x\n+y\n+z\n").build());

      round.run(other, new Settings(true, true, 2, 2.55, false), "");

      verify(panel)
          .record(other, List.of(new LedgerEntry.Read("e", LedgerEntry.Read.Coverage.SKIPPED)));
      verifyNoInteractions(checkout);
      assertThat(CodeReviewRound.allowed(RequestChange.defaults().withDiff("+x\n"))).isEqualTo(2);
    }
  }

  @Nested
  class JudgementPosting {
    private final SubjectCheckout.Open opened =
        new SubjectCheckout.Open(java.nio.file.Path.of("/c"), () -> {});

    @Test
    void changeReadThatFailedFaultsTheJobWithTheHostsCause() {
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url())).thenReturn(changeAnswer().failed());

      JobOutcome outcome = round.run(other, new Settings(true, true, 5000, 2.55, false), "");

      assertThat(outcome).isEqualTo(JobOutcome.faulted("the host refused"));
    }

    @Test
    void mergedRequestDropsItsJudgementUnreadAndUnposted() {
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url()))
          .thenReturn(changeAnswer().withState(RequestState.MERGED).build());

      round.run(other, new Settings(true, true, 5000, 2.55, false), "");

      verifyNoInteractions(checkout, panel, poster);
    }

    @Test
    void closedRequestDropsItsJudgementUnreadAndUnposted() {
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url()))
          .thenReturn(changeAnswer().withState(RequestState.CLOSED).build());

      round.run(other, new Settings(true, true, 5000, 2.55, false), "");

      verifyNoInteractions(checkout, panel, poster);
    }

    @Test
    void readThatFailedLeavesFailedEntryForTheHead() {
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url())).thenReturn(changeAnswer().withDiff("+x\n").build());
      when(checkout.open(any(), any())).thenReturn(Optional.of(opened));
      when(panel.review(any(), any(), any(), any(), any()))
          .thenReturn(RoundReviewer.Judgement.failed("the model timed out"));

      round.run(other, new Settings(true, true, 5000, 2.55, false), "");

      verify(panel).record(other, List.of(new LedgerEntry.Failed("e", "the model timed out")));
    }

    @Test
    void findingNamingFileAndLineIsPostedOnThatLineAndTheHeadIsRead() {
      String diff =
          "--- a/A.java\n+++ b/A.java\n@@ -1,2 +10,3 @@\n keep\n+int x = null;\n+int y = 2;\n";
      when(ledger.request(other.url())).thenReturn(nothing);
      when(notes.change("shop", other.url())).thenReturn(changeAnswer().withDiff(diff).build());
      when(checkout.open(any(), any())).thenReturn(Optional.of(opened));
      when(panel.review(any(), any(), any(), any(), any()))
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

      round.run(other, new Settings(true, true, 5000, 2.55, false), "");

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
