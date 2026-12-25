package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class StandRunTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final String CARDS =
      """
      {"tasks":[{"id":"ABC-42","owner":"YOU","roleResults":[{"role":"acceptance","ending":"PASSED"}],"actions":[]}]}\
      """;
  private static final String DONE =
      """
      {"tasks":{"ABC-42":{"status":"DONE"}}}\
      """;
  private static final String WORKING =
      """
      {"tasks":{"ABC-42":{"status":"IN_PROGRESS"}}}\
      """;

  @TempDir private Path dir;

  private final JagtEngine jagt = mock(JagtEngine.class);
  private final StandBoard board = mock(StandBoard.class);

  @BeforeEach
  void stubJagtAndItsBoard() {
    when(jagt.board()).thenReturn(board);
    JagtInspection inspection = mock(JagtInspection.class);
    when(jagt.inspection()).thenReturn(inspection);
    when(inspection.screens()).thenReturn("");
    when(inspection.windows()).thenReturn("work verify");
    when(board.tasks()).thenReturn(JSON.readTree(CARDS));
    when(board.open(any(), any(), any())).thenReturn(JSON.readTree("{}"));
  }

  @Nested
  class DriveOutcomes {
    @Test
    void driveEndsReachedOnceTheTaskIsAtTheStatusTheScriptWaitsFor() throws Exception {
      when(board.state()).thenReturn(JSON.readTree(DONE));
      try (var run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1")).build(jagt)) {
        Files.writeString(
            run.site().root().resolve("jagt-backend.log"), "{\"message\":\"master answered\"}\n");

        StandOutcome outcome =
            run.drive(
                new Script(
                    "ABC-42",
                    null,
                    "DONE",
                    Duration.ofSeconds(30),
                    Duration.ZERO,
                    List.of(),
                    false,
                    false));

        assertThat(outcome.ending()).isEqualTo(StandOutcome.Ending.REACHED);
        assertThat(outcome.status()).isEqualTo("DONE");
        assertThat(outcome.owner()).isEqualTo("YOU");
        assertThat(Files.readString(run.site().root().resolve("timeline.log")))
            .contains("stand open ABC-42 answered {}")
            .contains("ABC-42 DONE owner=YOU")
            .contains("stand tmux windows work verify")
            .contains("stand master read");
        verify(board).open("ABC-42", "proj", null);
        verify(board).run("verify");
        verify(board).run("deploy-conflict");
      }
    }

    @Test
    void driveEndsTimedOutWhenTheStatusIsNeverReached() throws Exception {
      when(board.state()).thenReturn(JSON.readTree(WORKING));
      try (var run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1")).build(jagt)) {

        StandOutcome outcome =
            run.drive(
                new Script(
                    "ABC-42",
                    null,
                    "DONE",
                    Duration.ofMillis(500),
                    Duration.ZERO,
                    List.of(),
                    false,
                    false));

        assertThat(outcome.ending()).isEqualTo(StandOutcome.Ending.TIMED_OUT);
        assertThat(outcome.status()).isEqualTo("IN_PROGRESS");
      }
    }

    @Test
    void driveEndsStoppedWithTheTriggerAndEvidenceOfTheStop() throws Exception {
      when(board.state())
          .thenReturn(
              JSON.readTree(
                  """
                  {"tasks":{"ABC-42":{"status":"IN_PROGRESS",
                    "stop":{"trigger":"MISS","evidence":"push refused"}}}}\
                  """));
      try (var run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1")).build(jagt)) {

        StandOutcome outcome =
            run.drive(
                new Script(
                    "ABC-42",
                    null,
                    "DONE",
                    Duration.ofSeconds(30),
                    Duration.ZERO,
                    List.of(),
                    false,
                    false));

        assertThat(outcome.stopped()).isTrue();
        assertThat(outcome.detail()).isEqualTo("MISS: push refused");
        assertThat(outcome.signals().stopTrigger()).isEqualTo("MISS");
      }
    }

    @Test
    void replayedRunEndsOnceItsRecordingIsDrainedAtTheStatusTheScriptWaitsFor() throws Exception {
      when(board.state()).thenReturn(JSON.readTree(DONE));
      Path recording = Files.writeString(dir.resolve("kept.jsonl"), "{\"kind\":\"OPENED\"}");
      try (var run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1"))
              .withReplayed(recording)
              .build(jagt)) {
        Files.writeString(
            run.site().root().resolve("jagt-backend.log"), "{\"message\":\"replay drained\"}\n");

        StandOutcome outcome =
            run.drive(
                new Script(
                    "ABC-42",
                    null,
                    "DONE",
                    Duration.ofSeconds(30),
                    Duration.ZERO,
                    List.of(),
                    false,
                    false));

        assertThat(outcome.ending()).isEqualTo(StandOutcome.Ending.REACHED);
      }
    }

    @Test
    void replayedRunStopsAtTheFirstDivergenceOfItsRecording() throws Exception {
      when(board.state()).thenReturn(JSON.readTree(WORKING));
      Path recording = Files.writeString(dir.resolve("kept.jsonl"), "{\"kind\":\"OPENED\"}");
      try (var run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1"))
              .withReplayed(recording)
              .build(jagt)) {
        Files.writeString(
            run.site().root().resolve("jagt-backend.log"),
            "{\"message\":\"replay diverged\",\"step\":\"verify\",\"cause\":\"no answer\"}\n");

        StandOutcome outcome =
            run.drive(
                new Script(
                    "ABC-42",
                    null,
                    "DONE",
                    Duration.ofSeconds(30),
                    Duration.ZERO,
                    List.of(),
                    false,
                    false));

        assertThat(outcome.ending()).isEqualTo(StandOutcome.Ending.TIMED_OUT);
        assertThat(run.evidence().replayLog().divergences()).containsExactly("verify: no answer");
      }
    }
  }

  @Nested
  class WorldEvents {
    @Test
    void worldEventsActThroughTheRunsBoardStoreProjectAndJagt() throws Exception {
      JagtEngine restarted = mock(JagtEngine.class);
      JagtInspection inspection = mock(JagtInspection.class);
      when(jagt.restart(Restart.JVM)).thenReturn(restarted);
      when(restarted.inspection()).thenReturn(inspection);
      when(inspection.screens()).thenReturn("");
      when(board.state()).thenReturn(JSON.readTree(DONE));
      try (StandRun run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1")).build(jagt)) {
        WorldEvent event =
            world -> {
              world.say("go on");
              world.restart(Restart.JVM);
              world.note("scratch " + world.scratch("outsider").getFileName());
              return world.store().equals(run.site().store())
                  && world.project().equals(run.site().project());
            };

        StandOutcome outcome =
            run.drive(
                new Script(
                    "ABC-42",
                    null,
                    "DONE",
                    Duration.ofSeconds(30),
                    Duration.ZERO,
                    List.of(event),
                    false,
                    false));

        assertThat(outcome.signals().unfired()).isZero();
        assertThat(Files.readString(run.site().root().resolve("timeline.log")))
            .contains("stand scratch outsider");
        verify(board).say("ABC-42", "go on");
        verify(jagt).restart(Restart.JVM);
      }
    }

    @Test
    void worldEventThatDoesNotFireStaysUnfiredInTheOutcome() throws Exception {
      when(board.state()).thenReturn(JSON.readTree(DONE));
      try (var run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1")).build(jagt)) {

        StandOutcome outcome =
            run.drive(
                new Script(
                    "ABC-42",
                    null,
                    "DONE",
                    Duration.ofMillis(500),
                    Duration.ZERO,
                    List.of(_ -> false),
                    false,
                    false));

        assertThat(outcome.signals().unfired()).isEqualTo(1);
      }
    }

    @Test
    void restartedJagtIsTheRunsJagtAndItsMarkerNamesTheNewPid() throws Exception {
      JagtEngine restarted = mock(JagtEngine.class);
      JagtInspection inspection = mock(JagtInspection.class);
      when(jagt.restart(Restart.JVM)).thenReturn(restarted);
      when(restarted.inspection()).thenReturn(inspection);
      when(inspection.screens()).thenReturn("");
      when(inspection.pid()).thenReturn(7L);
      when(restarted.port()).thenReturn(9);
      when(inspection.windows()).thenReturn("work");
      try (var run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1")).build(jagt)) {

        run.jagt().restart();

        assertThat(run.jagt().windows()).isEqualTo("work");
        assertThat(StandMarker.read(run.site().root(), 0).jagtPid()).isEqualTo(7);
      }
    }
  }

  @Nested
  class RunReporting {
    @Test
    void roleEndingIsTheCardsResultOfTheRoleAndEmptyForTaskNotOnTheBoard() throws Exception {
      try (var run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1")).build(jagt)) {

        assertThat(run.evidence().roleEnding("ABC-42", "acceptance")).isEqualTo("PASSED");
        assertThat(run.evidence().roleEnding("ABC-42", "checker")).isEmpty();
        assertThat(run.evidence().roleEnding("ABC-43", "acceptance")).isEmpty();
      }
    }

    @Test
    void acceptanceReportIsTheFileInTheFirstTasksWorktreeAndEmptyWithoutOne() throws Exception {
      Path worktree = Files.createDirectories(dir.resolve("worktree"));
      Files.writeString(worktree.resolve("acceptance-report.md"), "all met");
      when(board.state())
          .thenReturn(
              JSON.readTree(
                  "{\"tasks\":{\"ABC-42\":{\"repos\":[{\"worktreePath\":\"" + worktree + "\"}]}}}"),
              JSON.readTree("{\"tasks\":{\"ABC-42\":{\"repos\":[]}}}"));
      try (var run =
          TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1")).build(jagt)) {

        assertThat(run.evidence().acceptanceReport()).isEqualTo("all met");
        assertThat(run.evidence().acceptanceReport()).isEmpty();
      }
    }

    @Test
    void closingPassedRunStopsJagtAndDeletesItsRoot() throws Exception {
      Path root = dir.resolve("base/jagt-stand-41-1");
      try (var run = TestStandRunBuilder.standRun(root).build(jagt)) {
        run.passed();
      }

      verify(jagt).close();
      assertThat(root).doesNotExist();
    }
  }
}
