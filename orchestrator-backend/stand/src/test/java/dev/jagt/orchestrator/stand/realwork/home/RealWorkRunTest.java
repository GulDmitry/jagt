package dev.jagt.orchestrator.stand.realwork.home;

import static dev.jagt.orchestrator.stand.realwork.home.TestRealWorkCaseBuilder.realWorkCase;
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
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Track;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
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
            .withExpects(new Expectation("nothing opens", "", "the board is empty"))
            .build();

    Path record = dir.resolve("out/record.md");

    new RealWorkRun(work, RunTrack.SERVER, true, (_, _) -> server, clock, pauses::add)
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
  void liveRunEndsOnceTheFinishFileAppearsInItsHomeAndRecordsTheBoard() throws Exception {
    Files.writeString(dir.resolve("finish"), "");
    when(board.state()).thenReturn(JsonMapper.builder().build().readTree("{\"tasks\": {}}"));
    RealWorkCase work = realWorkCase().withArrives(new Arrival(List.of(), "", "")).build();

    Path record = dir.resolve("out/record.md");

    new RealWorkRun(work, RunTrack.DESKTOP, false, (_, _) -> server, clock, pauses::add)
        .writeTo(record);

    assertThat(Files.readString(record)).contains("# Z1 on the desktop track");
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
        new RealWorkCase(
            "Z1",
            "Invented",
            Track.BOTH,
            List.of(ExampleProject.SHELF_CLIENT),
            new Arrival(List.of("ABC-42 — fix the fines"), "", ""),
            new Expectation("", "", ""),
            List.of());
    RealWorkRun run =
        new RealWorkRun(work, RunTrack.SERVER, true, (_, _) -> server, clock, pauses::add);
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
  void liveRunFailsNamingTheFinishFileOnceTwelveHoursPassWithoutIt() throws Exception {
    RealWorkCase work =
        new RealWorkCase(
            "Z1",
            "Invented",
            Track.BOTH,
            List.of(),
            new Arrival(List.of(), "", ""),
            new Expectation("", "", ""),
            List.of());
    RealWorkRun run =
        new RealWorkRun(
            work,
            RunTrack.DESKTOP,
            false,
            (_, _) -> server,
            clock,
            pause -> {
              pauses.add(pause);
              clock.advance(pause);
            });
    Path record = dir.resolve("out/record.md");

    assertThatThrownBy(() -> run.writeTo(record))
        .isInstanceOf(StandFailure.class)
        .hasMessageContaining("finish never appeared within PT12H");

    assertThat(pauses).hasSize(43_201).containsOnly(Duration.ofSeconds(1));
    verify(server, never()).passed();
    assertThat(Files.exists(record)).isFalse();
  }
}
