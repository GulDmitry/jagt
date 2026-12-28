package dev.jagt.orchestrator.service.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RoundVerdictsTest {

  private final Clock clock = new FakeClock(Instant.ofEpochMilli(100_000_000));

  private final TaskState polling =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();

  private final ReviewFacts.Request openRequest =
      new ReviewFacts.Request(true, false, false, false, 0);

  private final ReviewFacts.Pipeline running = new ReviewFacts.Pipeline("running", "", "");

  private final ReviewFacts.Pipeline green = new ReviewFacts.Pipeline("success", "", "");

  private final ReviewFacts.Discussion oneThread =
      new ReviewFacts.Discussion(List.of("x"), List.of(), List.of(), 0);

  private final RoundIds threadT1 =
      new RoundIds.Read(
          List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("note_7"))),
          Optional.empty(),
          List.of());

  @TempDir private Path root;

  private StateService state;
  private StopLifts lifts;
  private RoundVerdicts rounds;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    lifts = taskStops().withRoot(root).lifts(state, clock);
    rounds = taskStops().withRoot(root).rounds(state, clock);
  }

  @Nested
  class RoundsRelayed {

    @Test
    void stopsTaskWhoseRoundsResolveNothing() {
      String key = "thread note_1 note_1\nthread note_2 note_2\nhead c0ffee\njob unit-tests";
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .round(rb ->
                  rb.trail(
                      RoundTrail.none()
                          .withRound(new RoundTrail.Round(1, 2, "first", RoundKey.stored(key)))
                          .withRound(new RoundTrail.Round(2, 2, "second", RoundKey.stored(key)))
                          .withRound(new RoundTrail.Round(3, 2, "third", RoundKey.stored(key)))))
              .build());
      ReviewFacts round =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("failed", "unit-tests\nCartTest failed", ""),
              oneThread);
      RoundIds ids =
          new RoundIds.Read(
              List.of(
                  new RoundIds.OpenThread(new HostId("note_1"), new HostId("note_1")),
                  new RoundIds.OpenThread(new HostId("note_2"), new HostId("note_2"))),
              Optional.of(new HostId("c0ffee")),
              List.of(new HostId("unit-tests")));

      RoundVerdicts.Relay fourth = rounds.round("ABC-42", round, ids, "brief 4");
      RoundVerdicts.Relay fifth = rounds.round("ABC-42", round, ids, "brief 5");

      assertThat(fourth).isEqualTo(RoundVerdicts.Relay.STOPPED);
      assertThat(fifth).isEqualTo(RoundVerdicts.Relay.STOPPED);
      assertThat(state.task("ABC-42").orElseThrow().work().stop())
          .extracting(TaskStop::trigger)
          .isEqualTo(TaskStop.Trigger.STALLED);
    }

    @Test
    void relaysTheStoppedRoundAgainOnceTheHumanLiftsTheStop() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .round(rb ->
                  rb.trail(
                      RoundTrail.none()
                          .withRound(
                              new RoundTrail.Round(
                                  1, 2, "same", RoundKey.stored("thread t1 note_7")))))
              .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.STALLED, 2, "3 rounds")))
              .build());

      lifts.lift("ABC-42");

      RoundVerdicts.Relay relay =
          rounds.round(
              "ABC-42", new ReviewFacts(openRequest, running, oneThread), threadT1, "same");

      assertThat(relay).isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void relaysTheSameRoundAgainWhereTheSessionAnsweredItWithPlan() {
      ReviewFacts round = new ReviewFacts(openRequest, running, oneThread);
      state.putTask("ABC-42", polling);
      rounds.round("ABC-42", round, threadT1, "brief");
      state.putTask(
          "ABC-42",
          state
              .task("ABC-42")
              .orElseThrow()
              .withStatus(TaskStatus.PLAN_PENDING, null, Long.MAX_VALUE));

      RoundVerdicts.Relay again = rounds.round("ABC-42", round, threadT1, "brief");

      assertThat(again).isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void relaysRoundTheLastRelayedOneRepeatsWhileTheSessionNeverNamedIt() {
      state.putTask("ABC-42", polling);
      ReviewFacts round = new ReviewFacts(openRequest, running, oneThread);

      RoundVerdicts.Relay first = rounds.round("ABC-42", round, threadT1, "brief");
      RoundVerdicts.Relay again = rounds.round("ABC-42", round, threadT1, "brief");

      assertThat(first).isEqualTo(RoundVerdicts.Relay.RELAY);
      assertThat(again).isEqualTo(RoundVerdicts.Relay.RELAY);
      assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().rounds()).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({"answered the previous round, RELAY", "fixed note_105840, UNCHANGED"})
    void relaysTheRoundAgainUnlessTheSessionsReportNamedIt(
        String report, RoundVerdicts.Relay expected) {
      state.putTask("ABC-42", polling);
      ReviewFacts round = new ReviewFacts(openRequest, green, oneThread);
      RoundIds ids =
          new RoundIds.Read(
              List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("note_105840"))),
              Optional.empty(),
              List.of());
      rounds.round("ABC-42", round, ids, "brief");
      state.updateTask("ABC-42", task -> task.withRound(r -> r.answeredBy(report)));

      RoundVerdicts.Relay again = rounds.round("ABC-42", round, ids, "brief");

      assertThat(again).isEqualTo(expected);
      assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().rounds()).hasSize(1);
    }

    @Test
    void keysTheHeadCommitOfEveryRoundAndTheFailingJobOfRedRound() {
      state.putTask("ABC-42", polling);
      RoundIds redIds =
          new RoundIds.Read(
              List.of(new RoundIds.OpenThread(new HostId("t101"), new HostId("101"))),
              Optional.of(new HostId("c0ffee")),
              List.of(new HostId("unit-tests")));
      RoundIds greenIds =
          new RoundIds.Read(
              List.of(new RoundIds.OpenThread(new HostId("t101"), new HostId("101"))),
              Optional.of(new HostId("c0ffee")),
              List.of());

      rounds.round(
          "ABC-42",
          new ReviewFacts(
              openRequest, new ReviewFacts.Pipeline("failed", "unit-tests", ""), oneThread),
          redIds,
          "red");
      rounds.round("ABC-42", new ReviewFacts(openRequest, running, oneThread), greenIds, "running");

      assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().rounds())
          .extracting(round -> round.key().stored())
          .containsExactly(
              "thread t101 101\nhead c0ffee\njob unit-tests", "thread t101 101\nhead c0ffee");
    }

    @Test
    void leavesGreenRoundNamingOnlyItsHeadUnchangedWhereTheHeadIsTheSame() {
      state.putTask("ABC-42", polling);
      ReviewFacts round =
          new ReviewFacts(
              openRequest, green, new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
      RoundIds headOnly =
          new RoundIds.Read(List.of(), Optional.of(new HostId("c0ffee")), List.of());

      rounds.round("ABC-42", round, headOnly, "brief");
      state.updateTask(
          "ABC-42", task -> task.withRound(r -> r.answeredBy("round " + rounds.tag(headOnly))));
      RoundVerdicts.Relay again = rounds.round("ABC-42", round, headOnly, "brief");

      assertThat(again).isEqualTo(RoundVerdicts.Relay.UNCHANGED);
    }

    @Test
    void relaysGreenRoundNamingOnlyItsHeadOnceNewHeadIsPushed() {
      state.putTask("ABC-42", polling);
      ReviewFacts round =
          new ReviewFacts(
              openRequest, green, new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
      RoundIds first = new RoundIds.Read(List.of(), Optional.of(new HostId("c0ffee")), List.of());
      RoundIds second = new RoundIds.Read(List.of(), Optional.of(new HostId("beef01")), List.of());

      rounds.round("ABC-42", round, first, "brief");
      state.updateTask(
          "ABC-42", task -> task.withRound(r -> r.answeredBy("round " + rounds.tag(first))));
      RoundVerdicts.Relay next = rounds.round("ABC-42", round, second, "brief");

      assertThat(next).isEqualTo(RoundVerdicts.Relay.RELAY);
    }
  }

  @Nested
  class RoundsNoted {

    @Test
    void answersReadOfTheSameThreadsAndNewestNotesAsUnchangedWhateverTheCopiedText() {
      state.putTask("ABC-42", polling);
      ReviewFacts first =
          new ReviewFacts(
              openRequest,
              green,
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1\nmia: Why?\nbot: Fair enough."),
                  List.of(),
                  List.of(),
                  0));
      ReviewFacts second =
          new ReviewFacts(
              openRequest,
              green,
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1\nmia: Why?\nbot: Fair enough, conceded."),
                  List.of(),
                  List.of(),
                  0));

      rounds.round("ABC-42", first, threadT1, "brief with one copy");
      state.updateTask("ABC-42", task -> task.withRound(r -> r.answeredBy("answered note_7")));
      RoundVerdicts.Relay again =
          rounds.round("ABC-42", second, threadT1, "brief with another copy");

      assertThat(again).isEqualTo(RoundVerdicts.Relay.UNCHANGED);
      assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().rounds()).hasSize(1);
    }

    @Test
    void relaysRoundWhereNewNoteCameOnTheSameThread() {
      state.putTask("ABC-42", polling);
      ReviewFacts round = new ReviewFacts(openRequest, green, oneThread);
      RoundIds newer =
          new RoundIds.Read(
              List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("note_8"))),
              Optional.empty(),
              List.of());

      rounds.round("ABC-42", round, threadT1, "brief one");
      RoundVerdicts.Relay next = rounds.round("ABC-42", round, newer, "brief two");

      assertThat(next).isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void answersTheSameFailingJobOnTheSameCommitAsUnchangedWhateverTheBriefsWording() {
      state.putTask("ABC-42", polling);
      ReviewFacts first =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("failed", "unit-tests\nCartTest failed: expected 60", ""),
              new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
      ReviewFacts second =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline(
                  "failed", "unit-tests\nCartTest failed: expected 60 but", ""),
              new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
      RoundIds ids =
          new RoundIds.Read(
              List.of(), Optional.of(new HostId("a1b2c3")), List.of(new HostId("job_9")));

      rounds.round("ABC-42", first, ids, "brief worded one way");
      state.updateTask(
          "ABC-42", task -> task.withRound(r -> r.answeredBy("round " + rounds.tag(ids))));
      RoundVerdicts.Relay again = rounds.round("ABC-42", second, ids, "brief worded another way");

      assertThat(again).isEqualTo(RoundVerdicts.Relay.UNCHANGED);
    }

    @Test
    void relaysTheSameFailingJobOnceNewCommitWasPushed() {
      state.putTask("ABC-42", polling);
      ReviewFacts round =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("failed", "unit-tests\nCartTest failed", ""),
              new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
      RoundIds before =
          new RoundIds.Read(
              List.of(), Optional.of(new HostId("a1b2c3")), List.of(new HostId("job_9")));
      RoundIds after =
          new RoundIds.Read(
              List.of(), Optional.of(new HostId("d4e5f6")), List.of(new HostId("job_9")));

      rounds.round("ABC-42", round, before, "same brief");
      RoundVerdicts.Relay next = rounds.round("ABC-42", round, after, "same brief");

      assertThat(next).isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void relaysThreadWithNewNoteWhileTheAgentsQuestionAboutTheChecksStands() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .standing(sb -> sb.report(AgentReport.QUESTION))
              .round(rb ->
                  rb.trail(
                      RoundTrail.none()
                          .withRound(
                              new RoundTrail.Round(
                                  1, 1, "a", RoundKey.stored("thread t1 note_7")))))
              .build());
      RoundIds newer =
          new RoundIds.Read(
              List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("note_8"))),
              Optional.empty(),
              List.of());

      RoundVerdicts.Relay relay =
          rounds.round("ABC-42", new ReviewFacts(openRequest, green, oneThread), newer, "brief");

      assertThat(relay).isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void holdsRoundWithNewHeadAndFailingJobButNoNewNoteWhileTheAgentsQuestionStands() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .standing(sb -> sb.report(AgentReport.QUESTION))
              .round(rb ->
                  rb.trail(
                      RoundTrail.none()
                          .withRound(
                              new RoundTrail.Round(
                                  1, 1, "a", RoundKey.stored("thread t1 note_7\nhead c0ffee")))))
              .build());
      RoundIds newHeadRed =
          new RoundIds.Read(
              List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("note_7"))),
              Optional.of(new HostId("beef01")),
              List.of(new HostId("unit-tests")));

      RoundVerdicts.Relay relay =
          rounds.round(
              "ABC-42", new ReviewFacts(openRequest, green, oneThread), newHeadRed, "brief");

      assertThat(relay).isEqualTo(RoundVerdicts.Relay.ASKING);
    }

    @Test
    void answersWhetherTheAgentsQuestionStandsOnTheTask() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .standing(sb -> sb.report(AgentReport.QUESTION))
              .build());
      state.putTask("ABC-2", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());

      assertThat(rounds.asking("ABC-1")).isTrue();
      assertThat(rounds.asking("ABC-2")).isFalse();
      assertThat(rounds.asking("ABC-9")).isFalse();
    }

    @Test
    void relaysRoundTheHostsIdsNameNothingEveryTime() {
      state.putTask("ABC-42", polling);
      ReviewFacts round = new ReviewFacts(openRequest, green, oneThread);
      RoundIds nothing = new RoundIds.Read(List.of(), Optional.of(new HostId("a1b2c3")), List.of());
      rounds.round("ABC-42", round, nothing, "brief");

      RoundVerdicts.Relay again = rounds.round("ABC-42", round, nothing, "brief");

      assertThat(again).isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void tellsRelayedRoundsNotesFromTheLastRoundRelayed() {
      state.putTask("ABC-42", polling);
      rounds.round(
          "ABC-42",
          new ReviewFacts(openRequest, green, oneThread),
          new RoundIds.Read(
              List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("note_1"))),
              Optional.empty(),
              List.of()),
          "brief 1");
      state.updateTask("ABC-42", task -> task.withRound(r -> r.answeredBy("answered note_1")));
      RoundIds next =
          new RoundIds.Read(
              List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("note_5"))),
              Optional.empty(),
              List.of());

      String since = rounds.sinceLast("ABC-42", next);

      assertThat(since).isEqualTo("Since the last round — new notes: 1.");
    }
  }
}
