package dev.jagt.orchestrator.service.stop.board;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BoardStopTest {

  private final FakeClock clock = new FakeClock(Instant.ofEpochMilli(7_000));

  @Test
  void startsStoppedWhereTheStopWasStandingAtTheLastRestart(@TempDir Path root) {
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    new BoardStop(paths.markerPaths(), clock).engage();

    BoardStop afterRestart = new BoardStop(paths.markerPaths(), clock);

    assertThat(afterRestart.stopped()).isTrue();
    assertThat(afterRestart.standing()).contains(new BoardStop.Standing(7_000));
  }

  @Test
  void keepsTheFirstMomentWhereStoppedAgain(@TempDir Path root) {
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    new BoardStop(paths.markerPaths(), clock).engage();

    clock.advance(Duration.ofSeconds(2));

    boolean engaged = new BoardStop(paths.markerPaths(), clock).engage();

    assertThat(engaged).isFalse();
    assertThat(new BoardStop(paths.markerPaths(), clock).standing())
        .contains(new BoardStop.Standing(7_000));
  }

  @Test
  void runsAgainOnceTheHumanLiftsTheStop(@TempDir Path root) {
    BoardStop stop = new BoardStop(orchestratorPaths().withRoot(root).build().markerPaths(), clock);
    stop.engage();

    boolean lifted = stop.lift();

    assertThat(lifted).isTrue();
    assertThat(stop.stopped()).isFalse();
    assertThat(stop.standing()).isEmpty();
  }

  @Test
  void engageFailsWhereTheStopCannotBeWritten(@TempDir Path root) throws IOException {
    Path file = Files.writeString(root.resolve("root"), "a file where the folder belongs");
    OrchestratorPaths paths = orchestratorPaths().withRoot(file).build();
    BoardStop stop = new BoardStop(paths.markerPaths(), clock);

    assertThatThrownBy(stop::engage).isInstanceOf(UncheckedIOException.class);
  }

  @Test
  void liftsNothingWhereNoStopStands(@TempDir Path root) {
    assertThat(
            new BoardStop(orchestratorPaths().withRoot(root).build().markerPaths(), clock).lift())
        .isFalse();
  }
}
