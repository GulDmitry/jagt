package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class LoopBreakerTest {

  private final List<StatusChange> fourShips =
      List.of(
          new StatusChange(TaskStatus.SHIPPING, 1_000, ActionOrigin.MASTER),
          new StatusChange(TaskStatus.SHIPPING, 2_000, ActionOrigin.MASTER),
          new StatusChange(TaskStatus.SHIPPING, 3_000, ActionOrigin.MASTER),
          new StatusChange(TaskStatus.SHIPPING, 4_000, ActionOrigin.MASTER));

  private final LoopBreaker breaker = new LoopBreaker(3, 4, 3, 20, Duration.ofHours(24));

  @Nested
  class ShipCeilingCount {
    @Test
    void stopsTheFifthShipWithinTheWindowWhereNoRoundBroughtNewNote() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(500, 5, "a", RoundKey.stored("thread t1 note_1")),
                  new RoundTrail.Round(1_500, 6, "b", RoundKey.stored("thread t1 note_1")),
                  new RoundTrail.Round(2_500, 5, "c", RoundKey.stored("thread t1 note_1")),
                  new RoundTrail.Round(3_500, 6, "d", RoundKey.stored("thread t1 note_1")),
                  new RoundTrail.Round(4_500, 5, "e", RoundKey.stored("thread t1 note_1"))),
              0);
      var stop = breaker.beforeShip(watch, fourShips, 5_000);

      assertThat(stop)
          .hasValueSatisfying(it -> {
            assertThat(it.trigger()).isEqualTo(TaskStop.Trigger.SHIPS);
            assertThat(it.evidence())
                .contains("ships without a new note in 24h: 4")
                .contains("threads per round: 5, 6, 5, 6, 5");
          });
    }

    @Test
    void countsNoShipTowardTheCeilingWhereTheAnsweringRoundHasBlankNoteFingerprint() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(500, 5, "a", RoundKey.stored("")),
                  new RoundTrail.Round(1_500, 6, "b", RoundKey.stored("")),
                  new RoundTrail.Round(2_500, 5, "c", RoundKey.stored("")),
                  new RoundTrail.Round(3_500, 6, "d", RoundKey.stored("")),
                  new RoundTrail.Round(4_500, 5, "e", RoundKey.stored(""))),
              0);
      assertThat(breaker.beforeShip(watch, fourShips, 5_000)).isEmpty();
    }

    @Test
    void countsEveryShipWhereNoRoundHasThreadData() {
      var stop = breaker.beforeShip(RoundTrail.none(), fourShips, 5_000);

      assertThat(stop)
          .hasValueSatisfying(
              it -> assertThat(it.evidence()).contains("ships without a new note in 24h: 4"));
    }

    @Test
    void shipsOfNewWorkAnsweringNoRoundNeverTripTheCeiling() {
      List<StatusChange> history =
          List.of(
              new StatusChange(
                  TaskStatus.SHIPPING, 1_000, ActionOrigin.MASTER, null, "tree-1", null),
              new StatusChange(
                  TaskStatus.SHIPPING, 2_000, ActionOrigin.MASTER, null, "tree-2", null),
              new StatusChange(
                  TaskStatus.SHIPPING, 3_000, ActionOrigin.MASTER, null, "tree-3", null),
              new StatusChange(
                  TaskStatus.SHIPPING, 4_000, ActionOrigin.MASTER, null, "tree-4", null));

      assertThat(breaker.beforeShip(RoundTrail.none(), history, 5_000)).isEmpty();
    }

    @Test
    void shipsOfOneUnchangedTreeAnsweringNoRoundTripTheCeiling() {
      List<StatusChange> history =
          List.of(
              new StatusChange(
                  TaskStatus.SHIPPING, 1_000, ActionOrigin.MASTER, null, "tree-1", null),
              new StatusChange(
                  TaskStatus.SHIPPING, 2_000, ActionOrigin.MASTER, null, "tree-1", null),
              new StatusChange(
                  TaskStatus.SHIPPING, 3_000, ActionOrigin.MASTER, null, "tree-1", null),
              new StatusChange(
                  TaskStatus.SHIPPING, 4_000, ActionOrigin.MASTER, null, "tree-1", null),
              new StatusChange(
                  TaskStatus.SHIPPING, 4_500, ActionOrigin.MASTER, null, "tree-1", null));

      var stop = breaker.beforeShip(RoundTrail.none(), history, 5_000);

      assertThat(stop)
          .hasValueSatisfying(
              it -> assertThat(it.evidence()).contains("ships without a new note in 24h: 4"));
    }

    @Test
    void countsNoShipOlderThanTheWindow() {
      long day = Duration.ofHours(24).toMillis();
      List<StatusChange> history =
          List.of(
              new StatusChange(TaskStatus.SHIPPING, 1_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.SHIPPING, 2_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.SHIPPING, 3_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.SHIPPING, day + 4_000, ActionOrigin.MASTER));

      assertThat(breaker.beforeShip(RoundTrail.none(), history, day + 5_000)).isEmpty();
    }

    @Test
    void countsOnlyTheShipsAmongTheStepsTaken() {
      List<StatusChange> history =
          List.of(
              new StatusChange(TaskStatus.IN_PROGRESS, 1_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.SHIPPING, 2_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.IN_PROGRESS, 3_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.SHIPPING, 4_000, ActionOrigin.MASTER));

      assertThat(breaker.beforeShip(RoundTrail.none(), history, 5_000)).isEmpty();
    }
  }

  @Nested
  class NoteBasedLoopStop {
    @Test
    void stopsOnRoundsOfOneKeyWhateverTheModelWroteInEachBrief() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(
                      1, 2, "first wording", RoundKey.stored("thread t1 101\nhead c0ffee")),
                  new RoundTrail.Round(
                      2, 2, "second wording", RoundKey.stored("thread t1 101\nhead c0ffee")),
                  new RoundTrail.Round(
                      3, 2, "third wording", RoundKey.stored("thread t1 101\nhead c0ffee")),
                  new RoundTrail.Round(
                      4, 2, "fourth wording", RoundKey.stored("thread t1 101\nhead c0ffee"))),
              0);

      var stop = breaker.afterRound(watch, List.of(), 5);

      assertThat(stop)
          .hasValueSatisfying(it -> assertThat(it.trigger()).isEqualTo(TaskStop.Trigger.STALLED));
    }

    @Test
    void stopsAfterThreeRoundsRunningThatBroughtNoNewNoteWithTheSameJobFailing() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(
                      1, 10, "a", RoundKey.stored("thread t1 note_1\njob unit-tests")),
                  new RoundTrail.Round(
                      2, 10, "b", RoundKey.stored("thread t1 note_1\njob unit-tests")),
                  new RoundTrail.Round(
                      3, 10, "c", RoundKey.stored("thread t1 note_1\njob unit-tests")),
                  new RoundTrail.Round(
                      4, 11, "d", RoundKey.stored("thread t1 note_1\njob unit-tests"))),
              0);

      var stop = breaker.afterRound(watch, List.of(), 5);

      assertThat(stop)
          .hasValueSatisfying(it -> {
            assertThat(it.trigger()).isEqualTo(TaskStop.Trigger.STALLED);
            assertThat(it.evidence()).contains("threads per round: 10, 10, 10, 11");
          });
    }

    @Test
    void keepsRelayingWhereEveryRoundBroughtNewNote() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(1, 10, "a", RoundKey.stored("thread t1 note_1\njob sonar")),
                  new RoundTrail.Round(2, 10, "b", RoundKey.stored("thread t1 note_2\njob sonar")),
                  new RoundTrail.Round(3, 6, "c", RoundKey.stored("thread t1 note_3")),
                  new RoundTrail.Round(4, 5, "d", RoundKey.stored("thread t1 note_4")),
                  new RoundTrail.Round(5, 5, "e", RoundKey.stored("thread t1 note_5")),
                  new RoundTrail.Round(6, 5, "f", RoundKey.stored("thread t1 note_6"))),
              0);

      assertThat(breaker.afterRound(watch, List.of(), 7)).isEmpty();
    }

    @Test
    void countsAgainFromNewNoteWhereTheRoundsBeforeBroughtNone() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(1, 2, "a", RoundKey.stored("thread t1 note_1")),
                  new RoundTrail.Round(2, 2, "b", RoundKey.stored("thread t1 note_1")),
                  new RoundTrail.Round(3, 2, "c", RoundKey.stored("thread t1 note_1")),
                  new RoundTrail.Round(4, 2, "d", RoundKey.stored("thread t1 note_2")),
                  new RoundTrail.Round(5, 2, "e", RoundKey.stored("thread t1 note_2"))),
              0);

      assertThat(breaker.afterRound(watch, List.of(), 6)).isEmpty();
    }

    @Test
    void keepsRelayingWhenAnotherJobFailsThanTheRoundBefore() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(1, 10, "a", RoundKey.stored("job unit-tests")),
                  new RoundTrail.Round(2, 10, "b", RoundKey.stored("job unit-tests")),
                  new RoundTrail.Round(3, 10, "c", RoundKey.stored("job unit-tests")),
                  new RoundTrail.Round(4, 10, "d", RoundKey.stored("job lint"))),
              0);

      assertThat(breaker.afterRound(watch, List.of(), 5)).isEmpty();
    }

    @Test
    void neverStopsAsStalledRoundsWhoseKeyIsUnknown() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(1, 10, "a", RoundKey.unknown()),
                  new RoundTrail.Round(2, 10, "b", RoundKey.unknown()),
                  new RoundTrail.Round(3, 10, "c", RoundKey.unknown()),
                  new RoundTrail.Round(4, 10, "d", RoundKey.unknown())),
              0);

      assertThat(breaker.afterRound(watch, List.of(), 5)).isEmpty();
    }

    @Test
    void letsTaskShipAgainWhileEveryRoundBroughtNewNote() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(500, 3, "a", RoundKey.stored("thread t1 note_1")),
                  new RoundTrail.Round(1_500, 2, "b", RoundKey.stored("thread t1 note_2")),
                  new RoundTrail.Round(2_500, 1, "c", RoundKey.stored("thread t1 note_3")),
                  new RoundTrail.Round(3_500, 0, "d", RoundKey.stored("thread t1 note_4"))),
              0);
      List<StatusChange> history =
          List.of(
              new StatusChange(TaskStatus.SHIPPING, 1_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.SHIPPING, 2_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.SHIPPING, 3_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.SHIPPING, 4_000, ActionOrigin.MASTER),
              new StatusChange(TaskStatus.SHIPPING, 4_500, ActionOrigin.MASTER));

      assertThat(breaker.beforeShip(watch, history, 5_000)).isEmpty();
    }
  }

  @Nested
  class RoundRelayCount {
    @Test
    void sendsRoundAgainOnceTheHumanLiftedTheStopItsRunTripped() {
      Turn turn =
          Turn.none()
              .relayed("verify", "a", "", 1)
              .relayed("verify", "b", "", 2)
              .relayed("verify", "c", "", 3);

      var stop = breaker.beforeRound("verify", turn, RoundTrail.liftedAt(3), 4);

      assertThat(stop).isEmpty();
    }

    @Test
    void countsNoRoundSentAtTheMomentOfTheLift() {
      Turn turn =
          Turn.none()
              .relayed("verify", "a", "", 1)
              .relayed("verify", "b", "", 2)
              .relayed("verify", "c", "", 3);

      var stop = breaker.beforeRound("verify", turn, RoundTrail.liftedAt(1), 4);

      assertThat(stop).isEmpty();
    }

    @Test
    void countsNoShipAskedAtTheMomentOfTheLift() {
      assertThat(breaker.beforeShip(RoundTrail.liftedAt(1_000), fourShips, 5_000)).isEmpty();
    }

    @Test
    void countsShipAsAnsweringTheRoundReadAtTheSameMoment() {
      RoundTrail watch =
          new RoundTrail(
              List.of(
                  new RoundTrail.Round(100, 5, "a", RoundKey.stored("thread t1 note_1")),
                  new RoundTrail.Round(1_000, 3, "b", RoundKey.stored("thread t1 note_2"))),
              0);
      List<StatusChange> history =
          List.of(new StatusChange(TaskStatus.SHIPPING, 1_000, ActionOrigin.MASTER));

      var stop =
          new LoopBreaker(3, 1, 3, 20, Duration.ofHours(24)).beforeShip(watch, history, 2_000);

      assertThat(stop).isEmpty();
    }

    @Test
    void forgetsRoundsOlderThanItsWindow() {
      Turn turn =
          Turn.none()
              .relayed("verify", "a", "", 1)
              .relayed("verify", "b", "", 2)
              .relayed("verify", "c", "", 3);

      var stop =
          breaker.beforeRound("verify", turn, RoundTrail.none(), Duration.ofHours(25).toMillis());

      assertThat(stop).isEmpty();
    }

    @Test
    void countsOnlyTheRoundsOfTheStepRunningSinceAnotherStepWasRelayed() {
      Turn turn =
          Turn.none()
              .relayed("verify", "a", "", 1)
              .relayed("verify", "b", "", 2)
              .relayed("answered", "c", "", 3)
              .relayed("verify", "d", "", 4);

      var stop = breaker.beforeRound("verify", turn, RoundTrail.none(), 5);

      assertThat(stop).isEmpty();
    }

    @Test
    void stopsTheRoundPastTheCeilingTheOwnerSet() {
      Turn turn =
          Turn.none().relayed("round-not-ready", "a", "", 1).relayed("round-not-ready", "b", "", 2);

      var stop =
          new LoopBreaker(3, 4, 2, 20, Duration.ofHours(24))
              .beforeRound("round-not-ready", turn, RoundTrail.none(), 3);

      assertThat(stop)
          .hasValueSatisfying(it ->
              assertThat(it.evidence())
                  .isEqualTo("round-not-ready sent 2 rounds running in 24h; the next one was not"));
    }

    @Test
    void sendsRoundAgainWhereEachOfTheRoundsRunningAnsweredAnotherReport() {
      Turn turn =
          Turn.none()
              .relayed("round-not-ready", "a", "plan 1", 1)
              .relayed("round-not-ready", "b", "plan 2", 2)
              .relayed("round-not-ready", "c", "plan 3", 3);

      var stop = breaker.beforeRound("round-not-ready", turn, RoundTrail.none(), 4);

      assertThat(stop).isEmpty();
    }

    @Test
    void stopsTheRoundWhereEachOfTheRoundsRunningAnsweredTheSameReport() {
      Turn turn =
          Turn.none()
              .relayed("round-not-ready", "a", "plan 1", 1)
              .relayed("round-not-ready", "b", "plan 1", 2)
              .relayed("round-not-ready", "c", "plan 1", 3);

      var stop = breaker.beforeRound("round-not-ready", turn, RoundTrail.none(), 4);

      assertThat(stop)
          .hasValueSatisfying(it -> assertThat(it.trigger()).isEqualTo(TaskStop.Trigger.ROUNDS));
    }
  }

  @Nested
  class UnattendedMoveCeiling {
    @Test
    void stopsTheMoveWhereTheTaskMadeTwentyUnattendedMovesInTheHour() {
      List<StatusChange> history =
          java.util.stream.IntStream.range(0, 20)
              .mapToObj(
                  i -> new StatusChange(TaskStatus.CI_POLLING, 3_000_000 + i, ActionOrigin.MASTER))
              .toList();

      var stop = breaker.beforeMove(history, RoundTrail.none(), 3_100_000);

      assertThat(stop)
          .hasValueSatisfying(it -> {
            assertThat(it.trigger()).isEqualTo(TaskStop.Trigger.PACE);
            assertThat(it.evidence())
                .isEqualTo("20 unattended moves in 1h; the next one was not made");
          });
    }

    @ParameterizedTest
    @EnumSource(names = {"MASTER", "ACCEPTANCE", "AUTO_REVIEW", "TRACKER", "JAGT", "CODE_HOST"})
    void countsTheMovesOfEveryUnattendedOrigin(ActionOrigin origin) {
      List<StatusChange> history =
          java.util.stream.IntStream.range(0, 20)
              .mapToObj(i -> new StatusChange(TaskStatus.CI_POLLING, 3_000_000 + i, origin))
              .toList();

      var stop = breaker.beforeMove(history, RoundTrail.none(), 3_100_000);

      assertThat(stop).isPresent();
    }

    @ParameterizedTest
    @EnumSource(names = {"BOARD", "PALETTE", "MCP", "ROOT"})
    void countsNoMoveSessionOrTheHumanMade(ActionOrigin origin) {
      List<StatusChange> history =
          java.util.stream.IntStream.range(0, 20)
              .mapToObj(i -> new StatusChange(TaskStatus.CI_POLLING, 3_000_000 + i, origin))
              .toList();

      var stop = breaker.beforeMove(history, RoundTrail.none(), 3_100_000);

      assertThat(stop).isEmpty();
    }

    @Test
    void allowsTheMoveWhereTheTwentyMovesStartedBeforeTheLastHour() {
      List<StatusChange> history =
          java.util.stream.IntStream.range(0, 20)
              .mapToObj(
                  i -> new StatusChange(TaskStatus.CI_POLLING, 3_000_000 + i, ActionOrigin.MASTER))
              .toList();

      var stop = breaker.beforeMove(history, RoundTrail.none(), 6_700_000);

      assertThat(stop).isEmpty();
    }

    @Test
    void allowsTheMoveWhereSomeOfTheTwentyCameBeforeTheLift() {
      List<StatusChange> history =
          java.util.stream.IntStream.range(0, 20)
              .mapToObj(
                  i -> new StatusChange(TaskStatus.CI_POLLING, 3_000_000 + i, ActionOrigin.MASTER))
              .toList();

      var stop = breaker.beforeMove(history, RoundTrail.liftedAt(3_000_010), 3_100_000);

      assertThat(stop).isEmpty();
    }

    @Test
    void allowsTheMoveWhereTheTwentyMovesLandedAtTheInstantTheHourBegan() {
      List<StatusChange> history =
          java.util.stream.IntStream.range(0, 20)
              .mapToObj(
                  _ -> new StatusChange(TaskStatus.CI_POLLING, 3_000_000, ActionOrigin.MASTER))
              .toList();

      assertThat(breaker.beforeMove(history, RoundTrail.none(), 6_600_000)).isEmpty();
    }
  }

  @Nested
  class ShipPressedOnTree {
    @Test
    void countsNoShipFromBeforeTheHumanLiftedTheLastStop() {
      assertThat(breaker.beforeShip(RoundTrail.liftedAt(4_500), fourShips, 5_000)).isEmpty();
    }

    @Test
    void stopsTheShipPressedOnTheTreeOfEveryShipBefore() {
      List<StatusChange> history =
          List.of(
              new StatusChange(TaskStatus.SHIPPING, 1_000, ActionOrigin.MASTER).on("t1"),
              new StatusChange(TaskStatus.SHIPPING, 2_000, ActionOrigin.MASTER).on("t1"),
              new StatusChange(TaskStatus.SHIPPING, 3_000, ActionOrigin.MASTER).on("t1"),
              new StatusChange(TaskStatus.SHIPPING, 4_000, ActionOrigin.MASTER).on("t1"),
              new StatusChange(TaskStatus.SHIPPING, 5_000, ActionOrigin.MASTER).on("t1"));

      var stop = breaker.beforeShip(RoundTrail.none(), history, 6_000);

      assertThat(stop)
          .hasValueSatisfying(
              it -> assertThat(it.evidence()).contains("ships without a new note in 24h: 4"));
    }

    @Test
    void countsNoShipPressedOnTreeOtherThanTheShipBefore() {
      RoundTrail watch =
          new RoundTrail(
              List.of(new RoundTrail.Round(500, 5, "a", RoundKey.stored("thread t1 note_1"))), 0);
      List<StatusChange> history =
          List.of(
              new StatusChange(TaskStatus.SHIPPING, 1_000, ActionOrigin.MASTER).on("t1"),
              new StatusChange(TaskStatus.SHIPPING, 2_000, ActionOrigin.MASTER).on("t2"),
              new StatusChange(TaskStatus.SHIPPING, 3_000, ActionOrigin.MASTER).on("t3"),
              new StatusChange(TaskStatus.SHIPPING, 4_000, ActionOrigin.MASTER).on("t4"),
              new StatusChange(TaskStatus.SHIPPING, 5_000, ActionOrigin.MASTER).on("t5"));

      assertThat(breaker.beforeShip(watch, history, 6_000)).isEmpty();
    }
  }
}
