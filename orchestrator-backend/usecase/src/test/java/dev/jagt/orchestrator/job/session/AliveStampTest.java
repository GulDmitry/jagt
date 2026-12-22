package dev.jagt.orchestrator.job.session;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AliveStampTest {

  @Test
  void theNextStartReadsTheLastStampThisProcessWrote(@TempDir Path root) {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    new AliveStamp(
            paths.markerPaths(), Clock.fixed(Instant.parse("2026-11-05T07:00:00Z"), ZoneOffset.UTC))
        .run();

    long lastAlive = new AliveStamp(paths.markerPaths(), new FakeClock()).lastAliveBefore();

    assertThat(lastAlive).isEqualTo(1_793_862_000_000L);
  }

  @Test
  void anUnreadableStampReadsAsNoneLeft(@TempDir Path root) throws Exception {
    Files.writeString(root.resolve("alive"), "half-writ");
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());

    long lastAlive = new AliveStamp(paths.markerPaths(), new FakeClock()).lastAliveBefore();

    assertThat(lastAlive).isZero();
  }

  @Test
  void aRestartAppendsTheStretchFromTheLastStampOnItsFirstRunOnly(@TempDir Path root)
      throws Exception {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    new AliveStamp(
            paths.markerPaths(), Clock.fixed(Instant.parse("2026-11-05T07:00:00Z"), ZoneOffset.UTC))
        .run();
    AliveStamp restarted =
        new AliveStamp(
            paths.markerPaths(),
            Clock.fixed(Instant.parse("2026-11-05T09:30:00Z"), ZoneOffset.UTC));

    restarted.run();
    String afterFirstRun = Files.readString(root.resolve("downtimes"));
    restarted.run();

    assertThat(afterFirstRun).isEqualTo("1793862000000 1793871000000\n");
    assertThat(Files.readString(root.resolve("downtimes"))).isEqualTo(afterFirstRun);
  }

  @Test
  void aStampTwoHoursAfterTheLastOneAppendsThatGapAsDowntime(@TempDir Path root) throws Exception {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    FakeClock clock = new FakeClock();
    AliveStamp stamp = new AliveStamp(paths.markerPaths(), clock);
    stamp.run();

    clock.advance(Duration.ofHours(2));
    stamp.run();

    assertThat(Files.readString(root.resolve("downtimes")))
        .isEqualTo("1792749600000 1792756800000\n");
  }

  @Test
  void aStampOneIntervalAfterTheLastOneAppendsNoDowntime(@TempDir Path root) {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    FakeClock clock = new FakeClock();
    AliveStamp stamp = new AliveStamp(paths.markerPaths(), clock);
    stamp.run();

    clock.advance(Duration.ofMinutes(1));
    stamp.run();

    assertThat(root.resolve("downtimes")).doesNotExist();
  }

  @Test
  void aFirstStartWithNoStampAppendsNoDowntime(@TempDir Path root) {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());

    new AliveStamp(paths.markerPaths(), new FakeClock()).run();

    assertThat(root.resolve("downtimes")).doesNotExist();
  }
}
