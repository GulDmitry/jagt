package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DowntimeRecordTest {

  private static final Clock NOW = new FakeClock(Instant.ofEpochMilli(10_000_000));

  @Test
  void countsOnlyTheShareOfEachStretchInsideTheSpan(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("downtimes"), "100 300\n500 900\n");
    DowntimeRecord record =
        new DowntimeRecord(orchestratorPaths().withRoot(root).build().markerPaths(), NOW);

    assertThat(record.overlap(200, 600)).isEqualTo(200);
  }

  @Test
  void countsNothingWhereNoStretchTouchesTheSpan(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("downtimes"), "100 300\n");
    DowntimeRecord record =
        new DowntimeRecord(orchestratorPaths().withRoot(root).build().markerPaths(), NOW);

    assertThat(record.overlap(400, 600)).isZero();
  }

  @Test
  void countsNothingWhereNoFileWasWritten(@TempDir Path root) {
    DowntimeRecord record =
        new DowntimeRecord(orchestratorPaths().withRoot(root).build().markerPaths(), NOW);

    assertThat(record.overlap(0, 1_000)).isZero();
  }

  @Test
  void skipsLineItCannotRead(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("downtimes"), "100 300\nhalf-writ\n");
    DowntimeRecord record =
        new DowntimeRecord(orchestratorPaths().withRoot(root).build().markerPaths(), NOW);

    assertThat(record.overlap(0, 1_000)).isEqualTo(200);
  }

  @Test
  void countsTheOpenGapSinceTheLastStampWhenItIsPastTheLimit(@TempDir Path root)
      throws IOException {
    var markers = orchestratorPaths().withRoot(root).build().markerPaths();
    Files.writeString(markers.alive(), Instant.ofEpochMilli(4_000_000).toString());
    DowntimeRecord record = new DowntimeRecord(markers, NOW);

    assertThat(record.overlap(3_000_000, 9_000_000)).isEqualTo(5_000_000);
  }

  @Test
  void countsNothingOfTheGapSinceTheLastStampWhenItIsExactlyTheLimit(@TempDir Path root)
      throws IOException {
    var markers = orchestratorPaths().withRoot(root).build().markerPaths();
    Files.writeString(markers.alive(), Instant.ofEpochMilli(9_700_000).toString());
    DowntimeRecord record = new DowntimeRecord(markers, NOW);

    assertThat(record.overlap(9_000_000, 10_000_000)).isZero();
  }

  @Test
  void countsNothingOfTheGapSinceTheLastStampWhenItIsWithinTheLimit(@TempDir Path root)
      throws IOException {
    var markers = orchestratorPaths().withRoot(root).build().markerPaths();
    Files.writeString(markers.alive(), Instant.ofEpochMilli(9_800_000).toString());
    DowntimeRecord record = new DowntimeRecord(markers, NOW);

    assertThat(record.overlap(9_000_000, 10_000_000)).isZero();
  }
}
