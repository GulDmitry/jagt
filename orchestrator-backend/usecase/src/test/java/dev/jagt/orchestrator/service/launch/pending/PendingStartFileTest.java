package dev.jagt.orchestrator.service.launch.pending;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.PendingStart.Placement;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class PendingStartFileTest {

  @Test
  @Tag("scenario:shutdown/a-restart-logs-each-leftover")
  void firstReadLogsNoStartThatWasOnlyHeldBack(@TempDir Path root) {
    var paths = orchestratorPaths().withRoot(root).build();
    new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock())
        .waits("ABC-42", LaunchRequest.of("ABC-42"), Placement.PLACED, "no room");
    var restarted = new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock());

    try (FakeLogCapture log = new FakeLogCapture(PendingStartFile.class)) {
      restarted.waiting();

      assertThat(log.events()).isEmpty();
    }
  }
}
