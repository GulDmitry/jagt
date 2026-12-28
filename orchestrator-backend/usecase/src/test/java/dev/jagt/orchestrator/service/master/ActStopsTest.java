package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.master.ActStop.Cause;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ActStopsTest {

  @TempDir private Path root;

  private ActStops stops;

  @BeforeEach
  void stopsOverTheTempRoot() {
    var paths = orchestratorPaths().withRoot(root).build();
    stops =
        new ActStops(
            new MasterBrake(
                paths.markerPaths(),
                new ActStrikeRecord(paths.markerPaths()),
                mock(BrakeStops.class)),
            new BoardStop(paths.markerPaths(), new FakeClock()));
  }

  @Test
  void namesThreeBadEndingsWhereActStoppedFileStands() throws IOException {
    Files.writeString(root.resolve("act-stopped"), "ABC-1\n");

    assertThat(stops.standing()).contains(new ActStop(Cause.STRIKES, null));
  }

  @Test
  void liftsNothingWhereNoStopStands() {
    assertThat(stops.lift()).isFalse();
  }

  @Test
  void liftsTheStop() throws IOException {
    Files.writeString(root.resolve("act-stopped"), "ABC-1\n");

    boolean lifted = stops.lift();

    assertThat(lifted).isTrue();
    assertThat(stops.standing()).isEmpty();
  }

  @Test
  void namesTheBoardStopAndItsMomentWhereOnlyTheBoardIsStopped() throws IOException {
    Files.writeString(root.resolve("board-stopped"), "1000");

    assertThat(stops.standing()).contains(new ActStop(Cause.BOARD, 1000L));
  }

  @Test
  void namesNoStopWhereNothingIsStopped() {
    assertThat(stops.standing()).isEmpty();
  }

  @Test
  void namesTheBoardStopFirstWhereActIsStoppedToo() throws IOException {
    Files.writeString(root.resolve("act-stopped"), "ABC-1\n");
    Files.writeString(root.resolve("board-stopped"), "1000");

    assertThat(stops.standing()).contains(new ActStop(Cause.BOARD, 1000L));
  }

  @Test
  void haltsWhereTheBoardIsStopped() throws IOException {
    Files.writeString(root.resolve("board-stopped"), "1000");

    assertThat(stops.halted()).isTrue();
  }

  @Test
  void haltsNothingWhereNothingIsStopped() {
    assertThat(stops.halted()).isFalse();
  }
}
