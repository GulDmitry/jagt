package dev.jagt.orchestrator.job.reconcile.stuck;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import tools.jackson.databind.json.JsonMapper;

public record TestStuckLogBuilder(Path root) {

  public static TestStuckLogBuilder stuckLog(Path root) {
    return new TestStuckLogBuilder(root);
  }

  public StuckLog build() {
    return new StuckLog(
        new JsonMapper(),
        Clock.fixed(Instant.ofEpochMilli(500), ZoneOffset.UTC),
        new RecordPaths(new Layout(root, root.resolve("state.json"))));
  }
}
