package dev.jagt.orchestrator.task.review;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class RoundTrailTest {

  @Nested
  class RoundAppendAndCap {
    @Test
    void appendsRoundAndKeepsTheLiftItCountsFrom() {
      RoundTrail grown =
          RoundTrail.liftedAt(500)
              .withRound(new RoundTrail.Round(600, 3, "a", RoundKey.stored("")))
              .withRound(new RoundTrail.Round(700, 2, "b", RoundKey.stored("")));

      assertThat(grown.rounds()).extracting(RoundTrail.Round::digest).containsExactly("a", "b");
      assertThat(grown.since()).isEqualTo(500);
    }

    @Test
    void keepsOnlyTheLastTwentyRounds() {
      RoundTrail grown =
          IntStream.rangeClosed(1, 21)
              .mapToObj(i -> new RoundTrail.Round(i, 1, "d" + i, RoundKey.unknown()))
              .reduce(RoundTrail.none(), RoundTrail::withRound, (_, second) -> second);

      assertThat(grown.rounds())
          .extracting(RoundTrail.Round::at)
          .containsExactlyElementsOf(LongStream.rangeClosed(2, 21).boxed().toList());
    }

    @Test
    void saysTheLastRoundWasRelayedOnlyForItsOwnDigest() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(new RoundTrail.Round(1, 3, "a", RoundKey.stored("")))
              .withRound(new RoundTrail.Round(2, 3, "b", RoundKey.stored("")));

      assertThat(trail.relayed("b")).isTrue();
      assertThat(trail.relayed("a")).isFalse();
    }

    @Test
    void relaysNothingBeforeTheFirstRound() {
      assertThat(RoundTrail.none().relayed("")).isFalse();
    }

    @Test
    void tellsNothingOnTheFirstRound() {
      RoundKey round = RoundKey.stored("thread a 11");

      assertThat(RoundTrail.none().sinceLast(round)).isEmpty();
    }
  }

  @Nested
  class LastRoundState {
    @Test
    void callsTheLastRoundUnfinishedWherePlanReportCameAfterIt() {
      RoundTrail trail =
          RoundTrail.none().withRound(new RoundTrail.Round(10, 3, "a", RoundKey.stored("")));

      assertThat(trail.divertedToPlan(List.of(new StatusChange(TaskStatus.PLAN_PENDING, 12, null))))
          .isTrue();
    }

    @Test
    void callsTheLastRoundUnfinishedWherePlanReportCameAtTheSameMoment() {
      RoundTrail trail =
          RoundTrail.none().withRound(new RoundTrail.Round(10, 3, "a", RoundKey.stored("")));

      assertThat(trail.divertedToPlan(List.of(new StatusChange(TaskStatus.PLAN_PENDING, 10, null))))
          .isTrue();
    }

    @Test
    void callsTheLastRoundDoneWhereThePlanReportCameBeforeIt() {
      RoundTrail trail =
          RoundTrail.none().withRound(new RoundTrail.Round(10, 3, "a", RoundKey.stored("")));

      assertThat(trail.divertedToPlan(List.of(new StatusChange(TaskStatus.PLAN_PENDING, 5, null))))
          .isFalse();
    }
  }

  @Nested
  class NewNoteHolding {
    @Test
    void holdsNoNewNoteOnlyWhereTheLastRoundCarriedThemAndNoChecksWereRedThenOrNow() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(new RoundTrail.Round(1, 2, "a", RoundKey.stored("thread t1 note_1")));
      RoundTrail redBefore =
          RoundTrail.none()
              .withRound(
                  new RoundTrail.Round(
                      1, 2, "a", RoundKey.stored("thread t1 note_1\njob unit-tests")));

      assertThat(trail.noNewNote(RoundKey.stored("thread t1 note_1"))).isTrue();
      assertThat(trail.noNewNote(RoundKey.stored("thread t1 note_1\njob unit-tests"))).isFalse();
      assertThat(redBefore.noNewNote(RoundKey.stored("thread t1 note_1"))).isFalse();
    }

    @Test
    void holdsNoNewNoteWhereTheKeyIsTheLastOnesWhateverTheModelWrote() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(
                  new RoundTrail.Round(1, 2, "a", RoundKey.stored("thread t1 101\nhead c0ffee")));

      assertThat(trail.noNewNote(RoundKey.stored("thread t1 101\nhead c0ffee"))).isTrue();
      assertThat(trail.noNewNote(RoundKey.stored("thread t1 101\nhead beef01"))).isFalse();
    }

    @Test
    void holdsNewNotesWhereTheyAreKnownAndTheLastRoundDidNotCarryThem() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(new RoundTrail.Round(1, 2, "a", RoundKey.stored("thread t1 note_1")));

      assertThat(trail.newNotes(RoundKey.stored("thread t1 note_2"))).isTrue();
      assertThat(trail.newNotes(RoundKey.stored("thread t1 note_1"))).isFalse();
      assertThat(RoundTrail.none().newNotes(RoundKey.stored("thread t1 note_2"))).isTrue();
      assertThat(RoundTrail.none().newNotes(RoundKey.unknown())).isFalse();
    }

    @Test
    void holdsNoNewNoteWhereOnlyTheHeadOrFailingJobChanged() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(
                  new RoundTrail.Round(
                      1, 2, "a", RoundKey.stored("thread t1 note_1\nhead c0ffee")));

      assertThat(trail.newNotes(RoundKey.stored("thread t1 note_1\nhead beef01"))).isFalse();
      assertThat(trail.newNotes(RoundKey.stored("thread t1 note_1\nhead c0ffee\njob unit-tests")))
          .isFalse();
      assertThat(RoundTrail.none().newNotes(RoundKey.stored("head c0ffee\njob unit-tests")))
          .isFalse();
    }
  }

  @Nested
  class NoteCountReporting {
    @Test
    void tellsHowManyNotesAreNewAndHowManyUnchangedSinceTheLastRound() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(new RoundTrail.Round(1, 2, "a", RoundKey.stored("thread 11\nthread 21")));
      RoundKey round = RoundKey.stored("thread a 12\nthread b 21\nthread c 31");

      String since = trail.sinceLast(round);

      assertThat(since).isEqualTo("Since the last round — new notes: 2; still open, unchanged: 1.");
    }

    @Test
    void saysNothingOfNewNotesWhereEveryNoteIsOneTheLastRoundCarried() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(new RoundTrail.Round(1, 1, "a", RoundKey.stored("thread 11")));
      RoundKey round = RoundKey.stored("thread a 11");

      assertThat(trail.sinceLast(round))
          .isEqualTo("Since the last round — still open, unchanged: 1.");
    }

    @Test
    void saysNothingOfUnchangedNotesWhereEveryNoteIsNew() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(new RoundTrail.Round(1, 1, "a", RoundKey.stored("thread 11")));
      RoundKey round = RoundKey.stored("thread a 12");

      assertThat(trail.sinceLast(round)).isEqualTo("Since the last round — new notes: 1.");
    }
  }

  @Nested
  class UnreadReads {
    @Test
    void keepsTheCausesOfTheUnreadReadsOldestFirstThroughStoredCopy() throws Exception {
      RoundTrail trail =
          RoundTrail.liftedAt(5)
              .withUnread(Observation.Cause.FAILED)
              .withUnread(Observation.Cause.CAPPED);
      JsonMapper mapper = new JsonMapper();

      RoundTrail reread = mapper.readValue(mapper.writeValueAsString(trail), RoundTrail.class);

      assertThat(reread.unread())
          .containsExactly(Observation.Cause.FAILED, Observation.Cause.CAPPED);
      assertThat(reread.since()).isEqualTo(5);
    }

    @Test
    void readsTrailStoredBeforeUnreadReadsAsHavingNone() throws Exception {
      RoundTrail reread =
          new JsonMapper().readValue("{\"rounds\":[],\"since\":7}", RoundTrail.class);

      assertThat(reread.unread()).isEmpty();
    }

    @Test
    void endsTheRunOfUnreadReadsOnceRoundReads() {
      RoundTrail trail = RoundTrail.none().withUnread(Observation.Cause.FAILED).withoutUnread();

      assertThat(trail.unread()).isEmpty();
    }
  }

  @Nested
  class ChangeAsked {
    @Test
    void taskWithNoRoundWasAskedNoChange() {
      assertThat(RoundTrail.none().askedNoChange()).isTrue();
    }

    @Test
    void roundWithNoThreadAndNoRedCheckAskedNoChange() {
      RoundTrail trail =
          RoundTrail.none().withRound(new RoundTrail.Round(1, 0, "a", RoundKey.stored("head abc")));

      assertThat(trail.askedNoChange()).isTrue();
    }

    @Test
    void roundWithOpenThreadAskedChange() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(new RoundTrail.Round(1, 1, "a", RoundKey.stored("thread n1")));

      assertThat(trail.askedNoChange()).isFalse();
    }

    @Test
    void roundWithRedCheckAskedChange() {
      RoundTrail trail =
          RoundTrail.none()
              .withRound(new RoundTrail.Round(1, 0, "a", RoundKey.stored("job unit-tests")));

      assertThat(trail.askedNoChange()).isFalse();
    }
  }
}
