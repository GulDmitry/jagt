package dev.jagt.orchestrator.stand.realwork.home;

import static dev.jagt.orchestrator.stand.realwork.home.TestRealWorkCaseBuilder.realWorkCase;
import static dev.jagt.orchestrator.stand.realwork.home.TestRealWorkRunBuilder.realWorkRun;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.stand.ServerRun;
import dev.jagt.orchestrator.stand.StandBoard;
import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Arrival;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Expectation;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class RealWorkRunTest {

  @TempDir private Path dir;

  private final ServerRun server = mock(ServerRun.class);
  private final StandBoard board = mock(StandBoard.class);
  private final FakeClock clock = new FakeClock();
  private final List<Duration> pauses = new ArrayList<>();

  @BeforeEach
  void serverOverTheTempHomeAndItsBoard() {
    when(server.board()).thenReturn(board);
    when(server.root()).thenReturn(dir);
  }

  @Test
  void dryRunOfCaseWithoutTicketsRecordsTheBoardAndMarksTheRunPassed() throws Exception {
    when(board.state()).thenReturn(JsonMapper.builder().build().readTree("{\"tasks\": {}}"));
    RealWorkCase work =
        realWorkCase()
            .withArrives(new Arrival(List.of(), "", ""))
            .withExpects(
                new Expectation(
                    "nothing opens", "", "the board is empty", "no task on the board", ""))
            .build();

    Path record = dir.resolve("out/record.md");

    realWorkRun(work, clock)
        .withTrack(RunTrack.SERVER)
        .withDry(true)
        .build(server, pauses::add)
        .writeTo(record);

    assertThat(Files.readString(record))
        .contains("# Z1 on the server track")
        .contains("no task on the board");
    verify(board).run("intake");
    verify(board, never()).press(anyString(), anyString());
    verify(server).passed();
    verify(server).close();
  }

  @Test
  @Tag("scenario:stand-engines/a-dry-case-misses-its-end-line")
  void dryRunThatMissesItsEndLineWritesTheRecordThenFailsNamingTheCaseAndKeepsItsHome()
      throws Exception {
    when(board.state()).thenReturn(JsonMapper.builder().build().readTree("{\"tasks\": {}}"));
    RealWorkCase work =
        realWorkCase()
            .withArrives(new Arrival(List.of(), "", ""))
            .withExpects(new Expectation("m", "", "e", "REVIEWED", ""))
            .build();
    RealWorkRun run =
        realWorkRun(work, clock)
            .withTrack(RunTrack.SERVER)
            .withDry(true)
            .build(server, pauses::add);
    Path record = dir.resolve("out/record.md");

    assertThatThrownBy(() -> run.writeTo(record))
        .isInstanceOf(StandFailure.class)
        .hasMessage("Z1 missed its dry end line 'REVIEWED'; observed status: none");

    assertThat(Files.readString(record)).contains("no task on the board");
    verify(server, never()).passed();
  }

  @Test
  @Tag("scenario:stand-engines/an-expected-red-case-misses")
  void dryRunOfExpectedRedCaseRecordsItsMissAndPasses() throws Exception {
    when(board.state()).thenReturn(JsonMapper.builder().build().readTree("{\"tasks\": {}}"));
    RealWorkCase work =
        realWorkCase()
            .withArrives(new Arrival(List.of(), "", ""))
            .withExpects(new Expectation("m", "", "e", "REVIEWED", "ABC-42"))
            .build();
    Path record = dir.resolve("out/record.md");

    realWorkRun(work, clock)
        .withTrack(RunTrack.SERVER)
        .withDry(true)
        .build(server, pauses::add)
        .writeTo(record);

    assertThat(Files.readString(record))
        .contains(
            "- expected-red Z1 missed its dry end line 'REVIEWED' (closed by ABC-42);"
                + " observed status: none");
    verify(server).passed();
  }

  @Test
  @Tag("scenario:stand-engines/an-expected-red-case-never-opens-its-task")
  void dryRunOfExpectedRedCaseWhoseTaskNeverOpensGoesOnToProveTheProjects() throws Exception {
    when(board.state()).thenReturn(JsonMapper.builder().build().readTree("{\"tasks\": {}}"));
    RealWorkCase work =
        realWorkCase()
            .withProjects(List.of(ExampleProject.SHELF_CLIENT))
            .withArrives(new Arrival(List.of("ABC-42 — fix the fines"), "", ""))
            .withExpects(new Expectation("m", "", "e", "REVIEW_PENDING", "ABC-43"))
            .build();
    RealWorkRun run =
        realWorkRun(work, clock)
            .withTrack(RunTrack.SERVER)
            .withDry(true)
            .build(server, clock::advance);

    assertThatThrownBy(() -> run.writeTo(dir.resolve("record.md")))
        .isInstanceOf(StandFailure.class)
        .hasMessageContaining("shelf-client")
        .hasMessageNotContaining("no task reached");
  }

  @Test
  void liveRunEndsOnceTheFinishFileAppearsInItsHomeAndRecordsTheBoard() throws Exception {
    Files.writeString(dir.resolve("finish"), "");
    when(board.state()).thenReturn(JsonMapper.builder().build().readTree("{\"tasks\": {}}"));
    RealWorkCase work = realWorkCase().withArrives(new Arrival(List.of(), "", "")).build();

    Path record = dir.resolve("out/record.md");

    realWorkRun(work, clock).build(server, pauses::add).writeTo(record);

    assertThat(Files.readString(record))
        .contains("# Z1 on the desktop track")
        .contains("stopped: finish file appeared");
    assertThat(pauses).isEmpty();
    verify(server).passed();
  }

  @Test
  void dryRunApprovesEachPlannedTaskAndWaitsForReviewBeforeProvingTheProjects() throws Exception {
    Files.createDirectories(dir.resolve("checkouts/shelf-client"));
    JsonNode none = JsonMapper.builder().build().readTree("{\"tasks\": {}}");
    JsonNode planned =
        JsonMapper.builder()
            .build()
            .readTree("{\"tasks\": {\"abc-42\": {\"status\": \"PLAN_PENDING\"}}}");
    JsonNode review =
        JsonMapper.builder()
            .build()
            .readTree("{\"tasks\": {\"abc-42\": {\"status\": \"REVIEW_PENDING\"}}}");
    when(board.state()).thenReturn(none, none, planned, planned, planned, review);
    RealWorkCase work =
        realWorkCase()
            .withProjects(List.of(ExampleProject.SHELF_CLIENT))
            .withArrives(new Arrival(List.of("ABC-42 — fix the fines"), "", ""))
            .build();
    RealWorkRun run =
        realWorkRun(work, clock)
            .withTrack(RunTrack.SERVER)
            .withDry(true)
            .build(server, pauses::add);
    Path record = dir.resolve("out/record.md");

    assertThatThrownBy(() -> run.writeTo(record))
        .isInstanceOf(StandFailure.class)
        .hasMessageContaining("shelf-client");

    verify(board).press("abc-42", "approve-plan");
    verify(board, times(6)).state();
    verify(server, never()).passed();
    verify(server).close();
    assertThat(pauses)
        .containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofSeconds(1));
  }

  @Test
  void liveRunRecordsTheWallLimitAsItsStopOnceFortyMinutesPassWithoutFinish() throws Exception {
    when(board.state()).thenReturn(JsonMapper.builder().build().readTree("{\"tasks\": {}}"));
    when(board.tasks()).thenReturn(JsonMapper.builder().build().readTree("{\"tasks\": []}"));
    RealWorkCase work = realWorkCase().withArrives(new Arrival(List.of(), "", "")).build();
    RealWorkRun run =
        realWorkRun(work, clock)
            .build(
                server,
                pause -> {
                  pauses.add(pause);
                  clock.advance(pause);
                });
    Path record = dir.resolve("out/record.md");

    run.writeTo(record);

    assertThat(pauses).hasSize(2_401).containsOnly(Duration.ofSeconds(1));
    assertThat(Files.readString(record)).contains("stopped: wall limit PT40M");
    verify(server).passed();
  }

  @Test
  void liveRunStopsNamingEveryTaskFinishedOnceTheBoardHoldsOnlyLandedTasks() throws Exception {
    when(board.state())
        .thenReturn(
            JsonMapper.builder()
                .build()
                .readTree("{\"tasks\": {\"ABC-42\": {\"status\": \"DEPLOYED\"}}}"));
    RealWorkCase work = realWorkCase().withArrives(new Arrival(List.of(), "", "")).build();
    Path record = dir.resolve("out/record.md");

    realWorkRun(work, clock).build(server, pauses::add).writeTo(record);

    assertThat(Files.readString(record)).contains("stopped: every task finished");
    assertThat(pauses).isEmpty();
  }
}
