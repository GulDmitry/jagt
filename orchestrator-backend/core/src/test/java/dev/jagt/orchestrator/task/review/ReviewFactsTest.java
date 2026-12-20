package dev.jagt.orchestrator.task.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ReviewFactsTest {

  @Nested
  class ThreadMoveToReviewer {
    @Test
    void movesThreadWhoseNewestNoteIsTheAgentsOwnToTheOnesAwaitingTheReviewer() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("rev: fix this\nbot: done", "rev: and this"),
                  List.of("old thread"),
                  List.of(),
                  0));

      ReviewFacts answered = facts.answeredBy("bot");

      assertThat(answered.discussion().threads()).containsExactly("rev: and this");
      assertThat(answered.discussion().awaitingReviewer())
          .containsExactly("old thread", "rev: fix this\nbot: done");
      assertThat(answered.request().exists()).isTrue();
      assertThat(answered.pipeline().status()).isEqualTo("success");
      assertThat(answered.request().openedAt()).isEqualTo(7);
    }

    @Test
    void keepsThreadWhoseNewestNoteOpensWithTheAiLineAwaitingTheAnswerWhoeverPostedIt() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/9#note_1\nbot: " + AiLine.TEXT + " Unbounded loop."),
                  List.of(),
                  List.of(),
                  0));

      ReviewFacts answered = facts.answeredBy("bot");

      assertThat(answered.discussion().threads()).hasSize(1);
      assertThat(answered.discussion().awaitingReviewer()).isEmpty();
    }

    @Test
    void waitsOnTheReviewerWhereTheAgentsReplyOpeningWithTheAiLineAnswersAnAiNote() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of(
                      "https://host/mr/9#note_1\nbot: "
                          + AiLine.TEXT
                          + " Unbounded loop.\nbot: "
                          + AiLine.TEXT
                          + " Bounded now."),
                  List.of(),
                  List.of(),
                  0));

      ReviewFacts answered = facts.answeredBy("bot");

      assertThat(answered.discussion().threads()).isEmpty();
      assertThat(answered.discussion().awaitingReviewer()).hasSize(1);
    }

    @Test
    void keepsThePipelineAddressWhenThreadsAreMovedToTheOnesAwaitingTheReviewer() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("failed", "unit-tests", "https://host.invalid/p/1"),
              new ReviewFacts.Discussion(List.of("bot: done"), List.of(), List.of("n1"), 0));

      assertThat(facts.answeredBy("bot").pipeline().url()).isEqualTo("https://host.invalid/p/1");
    }

    @Test
    void dropsThePipelineAddressWithTheChecksItLeftUnsaid() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("failed", "unit-tests", "https://host.invalid/p/1"),
              new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));

      assertThat(facts.withoutChecks().pipeline().url()).isEmpty();
    }

    @Test
    void keepsTheHostsNoteIdsWhenThreadMovesToTheReviewer() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("l1\nrev: a", "l2\nrev: b\nbot: done", "l3\nrev: c"),
                  List.of(),
                  List.of("note_1", "note_3"),
                  0));

      ReviewFacts answered = facts.answeredBy("bot");

      assertThat(answered.discussion().threads()).containsExactly("l1\nrev: a", "l3\nrev: c");
      assertThat(answered.discussion().newestNotes()).containsExactly("note_1", "note_3");
    }
  }

  @Nested
  class NewerNoteRelay {
    @Test
    void relaysOnlyTheNotesNewerThanTheAnswerPostedByHand() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of(
                      "https://host/mr/9#note_1\nrev: fix this\nbot: answered\nrev: still wrong"),
                  List.of(),
                  List.of(),
                  0));

      ReviewFacts answered = facts.answeredBy("bot");

      assertThat(answered.discussion().threads())
          .containsExactly("https://host/mr/9#note_1\nrev: still wrong");
    }

    @Test
    void relaysOnlyTheReviewersNoteWhereTheAnswerOpensTheThread() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("bot: answered\nrev: still wrong"), List.of(), List.of(), 0));

      ReviewFacts answered = facts.answeredBy("bot");

      assertThat(answered.discussion().threads()).containsExactly("rev: still wrong");
    }

    @Test
    void readsTheNewestNoteAsTheLastLineAndIgnoresSurroundingBlankSpace() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("bot: first\nrev: reply\n\n"), List.of(), List.of(), 0));

      assertThat(facts.answeredBy("bot").discussion().awaitingReviewer()).isEmpty();
    }
  }

  @Nested
  class AuthorMatching {
    @Test
    void matchesTheAccountWithoutAnAtSignOrCase() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of("rev: x\n@Bot: done"), List.of(), List.of(), 0));

      assertThat(facts.answeredBy(" @bot ").discussion().awaitingReviewer()).hasSize(1);
      assertThat(facts.answeredBy("BOT").discussion().awaitingReviewer()).hasSize(1);
    }

    @Test
    void movesNothingForBlankAccount() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of(": done"), List.of(), List.of(), 0));

      assertThat(facts.answeredBy(" ").discussion().awaitingReviewer()).isEmpty();
    }

    @Test
    void movesNothingForNewestNoteWithNoAuthor() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of("rev: x\n: bot says"), List.of(), List.of(), 0));

      assertThat(facts.answeredBy("bot").discussion().awaitingReviewer()).isEmpty();
    }

    @Test
    void movesNothingForAnEmptyThread() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of(""), List.of(), List.of(), 0));

      assertThat(facts.answeredBy("bot").discussion().threads()).containsExactly("");
    }
  }

  @Nested
  class NoteFingerprint {
    @Test
    void fingerprintsTheSameHostNoteIdsEquallyWhateverTheCopiedTextOrOrder() {
      ReviewFacts first =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("l2\nrev: b", "l1\nrev: a\nbot: fine"),
                  List.of(),
                  List.of("note_2", "note_1"),
                  0));
      ReviewFacts second =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 9),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("l1\nrev: a\nbot: fine, agreed", "other\nrev: b"),
                  List.of(),
                  List.of("note_1", "note_2"),
                  0));

      assertThat(first.noteFingerprint()).isEqualTo(second.noteFingerprint());
    }

    @Test
    void fingerprintsDifferentNoteIdDifferently() {
      ReviewFacts before =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of("l1\nrev: a"), List.of(), List.of("note_1"), 0));
      ReviewFacts after =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of("l1\nrev: a"), List.of(), List.of("note_2"), 0));

      assertThat(before.noteFingerprint()).isNotEqualTo(after.noteFingerprint());
    }

    @Test
    void fingerprintsNothingWhereTheHostGaveNoNoteId() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("l1\nrev: a", "l2\nrev: b"), List.of(), List.of(), 0));

      assertThat(facts.noteFingerprint()).isEmpty();
    }

    @Test
    void twoReadsWithBlankNoteIdAreNeverTheSameRound() {
      ReviewFacts first =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("l1\nrev: a"), List.of(), List.of("note_1", ""), 0));
      ReviewFacts second =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 9),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("l1\nrev: a"), List.of(), List.of("note_1", ""), 0));

      assertThat(first.noteKey().sameAs(second.noteKey())).isFalse();
    }
  }
}
