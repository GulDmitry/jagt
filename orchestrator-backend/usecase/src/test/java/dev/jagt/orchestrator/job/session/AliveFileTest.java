package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AliveFileTest {

  @Test
  void stampFailsWhereTheStampCannotBeWritten(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("alive"));
    AliveFile file = new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths());

    assertThatThrownBy(() -> file.stamp(Instant.parse("2026-11-05T07:00:00Z")))
        .isInstanceOf(UncheckedIOException.class);
  }

  @Test
  void appendDowntimeFailsWhereTheDowntimesCannotBeWritten(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve(DowntimeRecord.FILE));
    AliveFile file = new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths());

    assertThatThrownBy(() -> file.appendDowntime(1L, 2L)).isInstanceOf(UncheckedIOException.class);
  }
}
