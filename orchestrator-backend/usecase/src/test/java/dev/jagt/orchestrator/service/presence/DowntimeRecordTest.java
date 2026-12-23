package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DowntimeRecordTest {

  @Test
  void countsOnlyTheShareOfEachStretchInsideTheSpan(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("downtimes"), "100 300\n500 900\n");
    DowntimeRecord record =
        new DowntimeRecord(orchestratorPaths().withRoot(root).build().markerPaths());

    assertThat(record.overlap(200, 600)).isEqualTo(200);
  }

  @Test
  void countsNothingWhereNoStretchTouchesTheSpan(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("downtimes"), "100 300\n");
    DowntimeRecord record =
        new DowntimeRecord(orchestratorPaths().withRoot(root).build().markerPaths());

    assertThat(record.overlap(400, 600)).isZero();
  }

  @Test
  void countsNothingWhereNoFileWasWritten(@TempDir Path root) {
    DowntimeRecord record =
        new DowntimeRecord(orchestratorPaths().withRoot(root).build().markerPaths());

    assertThat(record.overlap(0, 1_000)).isZero();
  }

  @Test
  void skipsLineItCannotRead(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("downtimes"), "100 300\nhalf-writ\n");
    DowntimeRecord record =
        new DowntimeRecord(orchestratorPaths().withRoot(root).build().markerPaths());

    assertThat(record.overlap(0, 1_000)).isEqualTo(200);
  }
}
