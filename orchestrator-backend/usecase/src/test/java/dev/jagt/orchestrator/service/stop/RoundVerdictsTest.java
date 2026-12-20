package dev.jagt.orchestrator.service.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RoundVerdictsTest {

  private final Clock clock = Clock.fixed(Instant.ofEpochMilli(100_000_000), ZoneOffset.UTC);

  private final TaskState polling =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();

  private final ReviewFacts.Request openRequest =
      new ReviewFacts.Request(true, false, false, false, 0);

  private final ReviewFacts.Pipeline running = new ReviewFacts.Pipeline("running", "", "");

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
      state.putTask("ABC-42", polling);
      ReviewFacts round =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("failed", "unit-tests\nCartTest failed", ""),
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1", "https://host/mr/1#note_2"),
                  List.of(),
                  List.of("note_1", "note_2"),
                  0));
      rounds.round("ABC-42", round, "brief 1", "");
      rounds.round("ABC-42", round, "brief 2", "");
      rounds.round("ABC-42", round, "brief 3", "");

      RoundVerdicts.Relay fourth = rounds.round("ABC-42", round, "brief 4", "");
      RoundVerdicts.Relay fifth = rounds.round("ABC-42", round, "brief 5", "");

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
                  rb.trail(RoundTrail.none().withRound(new RoundTrail.Round(1, 2, "", "same", ""))))
              .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.STALLED, 2, "3 rounds")))
              .build());

      lifts.lift("ABC-42");

      assertThat(
              rounds.round(
                  "ABC-42",
                  new ReviewFacts(
                      openRequest,
                      running,
                      new ReviewFacts.Discussion(List.of("x"), List.of(), List.of(), 0)),
                  "same",
                  ""))
          .isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void relaysTheSameRoundAgainWhereTheSessionAnsweredItWithPlan() {
      ReviewFacts round =
          new ReviewFacts(
              openRequest,
              running,
              new ReviewFacts.Discussion(List.of("x"), List.of(), List.of(), 0));
      state.putTask("ABC-42", polling);
      rounds.round("ABC-42", round, "brief", "");
      state.putTask(
          "ABC-42",
          state
              .task("ABC-42")
              .orElseThrow()
              .withStatus(TaskStatus.PLAN_PENDING, null, Long.MAX_VALUE));

      RoundVerdicts.Relay again = rounds.round("ABC-42", round, "brief", "");

      assertThat(again).isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void answersRoundTheLastRelayedOneRepeatsAsUnchanged() {
      state.putTask("ABC-42", polling);
      ReviewFacts round =
          new ReviewFacts(
              openRequest,
              running,
              new ReviewFacts.Discussion(List.of("x"), List.of(), List.of(), 0));

      RoundVerdicts.Relay first = rounds.round("ABC-42", round, "brief", "");
      RoundVerdicts.Relay again = rounds.round("ABC-42", round, "brief", "");

      assertThat(first).isEqualTo(RoundVerdicts.Relay.RELAY);
      assertThat(again).isEqualTo(RoundVerdicts.Relay.UNCHANGED);
      assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().rounds()).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({"answered the previous round, RELAY", "fixed note_105840, UNCHANGED"})
    void relaysTheRoundAgainUnlessTheSessionsReportNamedIt(
        String report, RoundVerdicts.Relay expected) {
      state.putTask("ABC-42", polling);
      ReviewFacts round =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1"), List.of(), List.of("note_105840"), 0));
      rounds.round("ABC-42", round, "brief", "");
      state.updateTask("ABC-42", task -> task.withRound(r -> r.answeredBy(report)));

      RoundVerdicts.Relay again = rounds.round("ABC-42", round, "brief", "");

      assertThat(again).isEqualTo(expected);
      assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().rounds()).hasSize(1);
    }

    @Test
    void recordsTheFirstLineOfTheFailureOnlyForRedRound() {
      state.putTask("ABC-42", polling);

      rounds.round(
          "ABC-42",
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("failed", "unit-tests\nCartTest failed", ""),
              new ReviewFacts.Discussion(List.of("x"), List.of(), List.of(), 0)),
          "red",
          "");
      rounds.round(
          "ABC-42",
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("running", "unit-tests\nCartTest failed", ""),
              new ReviewFacts.Discussion(List.of("x"), List.of(), List.of(), 0)),
          "running",
          "");

      assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().rounds())
          .extracting(RoundTrail.Round::failing)
          .containsExactly("unit-tests", "");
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
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1\nmia: Why?\nbot: Fair enough."),
                  List.of(),
                  List.of("note_7"),
                  0));
      ReviewFacts second =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1\nmia: Why?\nbot: Fair enough, conceded."),
                  List.of(),
                  List.of("note_7"),
                  0));

      rounds.round("ABC-42", first, "brief with one copy", "");
      state.updateTask("ABC-42", task -> task.withRound(r -> r.answeredBy("answered note_7")));
      RoundVerdicts.Relay again = rounds.round("ABC-42", second, "brief with another copy", "");

      assertThat(again).isEqualTo(RoundVerdicts.Relay.UNCHANGED);
      assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().rounds()).hasSize(1);
    }

    @Test
    void relaysRoundWhereNewNoteCameOnTheSameThread() {
      state.putTask("ABC-42", polling);
      ReviewFacts first =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1\nmia: Why?"), List.of(), List.of("note_7"), 0));
      ReviewFacts second =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1\nmia: Why?\nmia: And this?"),
                  List.of(),
                  List.of("note_8"),
                  0));

      rounds.round("ABC-42", first, "brief one", "");
      RoundVerdicts.Relay next = rounds.round("ABC-42", second, "brief two", "");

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

      rounds.round("ABC-42", first, "brief worded one way", "api=a1b2c3");
      state.updateTask(
          "ABC-42",
          task -> task.withRound(r -> r.answeredBy("round " + rounds.tag(first, "api=a1b2c3"))));
      RoundVerdicts.Relay again =
          rounds.round("ABC-42", second, "brief worded another way", "api=a1b2c3");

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

      rounds.round("ABC-42", round, "same brief", "api=a1b2c3");
      RoundVerdicts.Relay next = rounds.round("ABC-42", round, "same brief", "api=d4e5f6");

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
                          .withRound(new RoundTrail.Round(1, 1, "", "a", "t1 note_7"))))
              .build());
      ReviewFacts answered =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("t1\nmia: And this?"), List.of(), List.of("note_8"), 0));

      RoundVerdicts.Relay relay = rounds.round("ABC-42", answered, "brief", "");

      assertThat(relay).isEqualTo(RoundVerdicts.Relay.RELAY);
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
    void relaysRoundWithOpenThreadsAndNoNoteWhateverTheBriefsWording() {
      state.putTask("ABC-42", polling);
      ReviewFacts round =
          new ReviewFacts(
              openRequest,
              running,
              new ReviewFacts.Discussion(List.of("x"), List.of(), List.of(), 0));
      rounds.round("ABC-42", round, "brief 1", "");

      RoundVerdicts.Relay again = rounds.round("ABC-42", round, "brief 2", "");

      assertThat(again).isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void relaysRoundWithNoThreadsAndGreenChecksWhateverTheBriefsWording() {
      state.putTask("ABC-42", polling);
      ReviewFacts round =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
      rounds.round("ABC-42", round, "brief 1", "");

      RoundVerdicts.Relay again = rounds.round("ABC-42", round, "brief 2", "");

      assertThat(again).isEqualTo(RoundVerdicts.Relay.RELAY);
    }

    @Test
    void tellsRelayedRoundsNotesFromTheLastRoundRelayed() {
      state.putTask("ABC-42", polling);
      rounds.round(
          "ABC-42",
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1"), List.of(), List.of("note_1"), 0)),
          "brief 1",
          "");
      state.updateTask("ABC-42", task -> task.withRound(r -> r.answeredBy("answered note_1")));
      ReviewFacts next =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("https://host/mr/1#note_1"), List.of(), List.of("note_5"), 0));

      String since = rounds.sinceLast("ABC-42", next);

      assertThat(since).isEqualTo("Since the last round — new notes: 1.");
    }
  }
}
