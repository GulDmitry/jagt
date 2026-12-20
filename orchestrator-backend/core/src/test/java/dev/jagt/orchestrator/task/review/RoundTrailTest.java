package dev.jagt.orchestrator.task.review;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class RoundTrailTest {

  @Nested
  class RoundAppendAndCap {
    @Test
    void appendsRoundAndKeepsTheLiftItCountsFrom() {
      RoundTrail grown =
          RoundTrail.liftedAt(500)
              .withRound(new RoundTrail.Round(600, 3, "", "a", ""))
              .withRound(new RoundTrail.Round(700, 2, "", "b", ""));

      assertThat(grown.rounds()).extracting(RoundTrail.Round::digest).containsExactly("a", "b");
      assertThat(grown.since()).isEqualTo(500);
    }

    @Test
    void keepsOnlyTheLastTwentyRounds() {
      RoundTrail grown =
          IntStream.rangeClosed(1, 21)
              .mapToObj(i -> new RoundTrail.Round(i, 1, "", "d" + i, ""))
              .reduce(RoundTrail.none(), RoundTrail::withRound, (_, second) -> second);

      assertThat(grown.rounds())
          .extracting(RoundTrail.Round::at)
          .containsExactlyElementsOf(LongStream.rangeClosed(2, 21).boxed().toList());
    }

    @Test
    void saysTheLastRoundWasRelayedOnlyForItsOwnDigest() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(new RoundTrail.Round(1, 3, "", "a", ""))
              .withRound(new RoundTrail.Round(2, 3, "", "b", ""));

      assertThat(trail.relayed("b")).isTrue();
      assertThat(trail.relayed("a")).isFalse();
    }

    @Test
    void relaysNothingBeforeTheFirstRound() {
      assertThat(RoundTrail.none().relayed("")).isFalse();
    }

    @Test
    void tellsNothingOnTheFirstRound() {
      ReviewFacts round =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("mr#note_1\nbot: rename"), List.of(), List.of("11"), 0));

      assertThat(RoundTrail.none().sinceLast(round)).isEmpty();
    }
  }

  @Nested
  class LastRoundState {
    @Test
    void callsTheLastRoundUnfinishedWherePlanReportCameAfterIt() {
      RoundTrail trail = RoundTrail.none().withRound(new RoundTrail.Round(10, 3, "", "a", ""));

      assertThat(trail.divertedToPlan(List.of(new StatusChange(TaskStatus.PLAN_PENDING, 12, null))))
          .isTrue();
    }

    @Test
    void callsTheLastRoundUnfinishedWherePlanReportCameAtTheSameMoment() {
      RoundTrail trail = RoundTrail.none().withRound(new RoundTrail.Round(10, 3, "", "a", ""));

      assertThat(trail.divertedToPlan(List.of(new StatusChange(TaskStatus.PLAN_PENDING, 10, null))))
          .isTrue();
    }

    @Test
    void callsTheLastRoundDoneWhereThePlanReportCameBeforeIt() {
      RoundTrail trail = RoundTrail.none().withRound(new RoundTrail.Round(10, 3, "", "a", ""));

      assertThat(trail.divertedToPlan(List.of(new StatusChange(TaskStatus.PLAN_PENDING, 5, null))))
          .isFalse();
    }
  }

  @Nested
  class NewNoteHolding {
    @Test
    void holdsNoNewNoteOnlyWhereTheLastRoundCarriedThemAndNoChecksWereRedThenOrNow() {
      RoundTrail trail =
          RoundTrail.none().withRound(new RoundTrail.Round(1, 2, "", "a", "t1 note_1"));
      RoundTrail redBefore =
          RoundTrail.none().withRound(new RoundTrail.Round(1, 2, "unit-tests", "a", "t1 note_1"));

      assertThat(trail.noNewNote("t1 note_1", "")).isTrue();
      assertThat(trail.noNewNote("t1 note_1", "unit-tests")).isFalse();
      assertThat(redBefore.noNewNote("t1 note_1", "")).isFalse();
    }

    @Test
    void holdsNoNewNoteWhereTheSameNoteIdsComeWithTheirThreadsWrittenAnotherWay() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(
                  new RoundTrail.Round(
                      1,
                      2,
                      "",
                      "a",
                      "https://host/abc/-/merge_requests/7#note_101 101\nsrc/Main.kt:12 202"));

      assertThat(trail.noNewNote("Main.kt:12 202\nsrc/Main.kt:30 101", "")).isTrue();
    }

    @Test
    void holdsNoNewNoteWhereOneRequestLinkedFromTwoRepositoriesCarriesItsThreadsTwice() {
      RoundTrail trail = RoundTrail.none().withRound(new RoundTrail.Round(1, 1, "", "a", "x 101"));

      assertThat(trail.noNewNote("[api] x 101\n[web] x 101", "")).isTrue();
    }

    @Test
    void holdsNewNotesWhereTheyAreKnownAndTheLastRoundDidNotCarryThem() {
      RoundTrail trail =
          RoundTrail.none().withRound(new RoundTrail.Round(1, 2, "", "a", "t1 note_1"));

      assertThat(trail.newNotes("t1 note_2")).isTrue();
      assertThat(trail.newNotes("t1 note_1")).isFalse();
      assertThat(RoundTrail.none().newNotes("t1 note_2")).isTrue();
      assertThat(RoundTrail.none().newNotes("")).isFalse();
    }
  }

  @Nested
  class NoteCountReporting {
    @Test
    void tellsHowManyNotesAreNewAndHowManyUnchangedSinceTheLastRound() {
      RoundTrail trail = RoundTrail.none().withRound(new RoundTrail.Round(1, 2, "", "a", "11\n21"));
      ReviewFacts round =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of(
                      "mr#note_1\nbot: still wrong",
                      "mr#note_2\nbot: drop it",
                      "mr#note_3\nbot: rename"),
                  List.of(),
                  List.of("12", "21", "31"),
                  0));

      String since = trail.sinceLast(round);

      assertThat(since).isEqualTo("Since the last round — new notes: 2; still open, unchanged: 1.");
    }

    @Test
    void saysNothingOfNewNotesWhereEveryNoteIsOneTheLastRoundCarried() {
      RoundTrail trail = RoundTrail.none().withRound(new RoundTrail.Round(1, 1, "", "a", "11"));
      ReviewFacts round =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("mr#note_1\nbot: rename"), List.of(), List.of("11"), 0));

      assertThat(trail.sinceLast(round))
          .isEqualTo("Since the last round — still open, unchanged: 1.");
    }

    @Test
    void saysNothingOfUnchangedNotesWhereEveryNoteIsNew() {
      RoundTrail trail = RoundTrail.none().withRound(new RoundTrail.Round(1, 1, "", "a", "11"));
      ReviewFacts round =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("mr#note_2\nbot: rename"), List.of(), List.of("12"), 0));

      assertThat(trail.sinceLast(round)).isEqualTo("Since the last round — new notes: 1.");
    }
  }
}
