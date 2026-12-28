package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AliveStampTest {

  @Test
  void theNextStartReadsTheLastStampThisProcessWrote(@TempDir Path root) {
    AliveFile file = new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths());
    new AliveStamp(file, Clock.fixed(Instant.parse("2026-11-05T07:00:00Z"), ZoneOffset.UTC)).run();

    long lastAlive = new AliveStamp(file, new FakeClock()).lastAliveBefore();

    assertThat(lastAlive).isEqualTo(1_793_862_000_000L);
  }

  @Test
  void anUnreadableStampReadsAsNoneLeft(@TempDir Path root) throws Exception {
    Files.writeString(root.resolve("alive"), "half-writ");
    AliveFile file = new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths());

    long lastAlive = new AliveStamp(file, new FakeClock()).lastAliveBefore();

    assertThat(lastAlive).isZero();
  }

  @Test
  void aRestartAppendsTheStretchFromTheLastStampOnItsFirstRunOnly(@TempDir Path root)
      throws Exception {
    AliveFile file = new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths());
    new AliveStamp(file, Clock.fixed(Instant.parse("2026-11-05T07:00:00Z"), ZoneOffset.UTC)).run();
    AliveStamp restarted =
        new AliveStamp(file, Clock.fixed(Instant.parse("2026-11-05T09:30:00Z"), ZoneOffset.UTC));

    restarted.run();
    String afterFirstRun = Files.readString(root.resolve("downtimes"));
    restarted.run();

    assertThat(afterFirstRun).isEqualTo("1793862000000 1793871000000\n");
    assertThat(Files.readString(root.resolve("downtimes"))).isEqualTo(afterFirstRun);
  }

  @Test
  void aStampTwoHoursAfterTheLastOneAppendsThatGapAsDowntime(@TempDir Path root) throws Exception {
    FakeClock clock = new FakeClock();
    AliveStamp stamp =
        new AliveStamp(
            new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths()), clock);
    stamp.run();

    clock.advance(Duration.ofHours(2));
    stamp.run();

    assertThat(Files.readString(root.resolve("downtimes")))
        .isEqualTo("1792749600000 1792756800000\n");
  }

  @Test
  void aStampOneIntervalAfterTheLastOneAppendsNoDowntime(@TempDir Path root) {
    FakeClock clock = new FakeClock();
    AliveStamp stamp =
        new AliveStamp(
            new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths()), clock);
    stamp.run();

    clock.advance(Duration.ofMinutes(1));
    stamp.run();

    assertThat(root.resolve("downtimes")).doesNotExist();
  }

  @Test
  void aStampExactlyTheGapLimitAfterTheLastOneAppendsNoDowntime(@TempDir Path root) {
    FakeClock clock = new FakeClock();
    AliveStamp stamp =
        new AliveStamp(
            new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths()), clock);
    stamp.run();

    clock.advance(DowntimeRecord.GAP_LIMIT);
    stamp.run();

    assertThat(root.resolve("downtimes")).doesNotExist();
  }

  @Test
  @Tag("scenario:unattended-work/a-job-cannot-write-its-own-file")
  void aStampThatCannotBeWrittenFailsTheRunForTheRunnerToReport(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("alive").resolve("held"));
    AliveStamp stamp =
        new AliveStamp(
            new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths()),
            new FakeClock());

    assertThatThrownBy(stamp::run).isInstanceOf(UncheckedIOException.class);
  }

  @Test
  void aFirstStartWithNoStampAppendsNoDowntime(@TempDir Path root) {
    new AliveStamp(
            new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths()),
            new FakeClock())
        .run();

    assertThat(root.resolve("downtimes")).doesNotExist();
  }
}
