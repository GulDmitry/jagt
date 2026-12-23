package dev.jagt.orchestrator.job.reconcile.stuck;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import tools.jackson.databind.json.JsonMapper;

public record TestStuckLogBuilder(Path root) {

  public static TestStuckLogBuilder stuckLog(Path root) {
    return new TestStuckLogBuilder(root);
  }

  public StuckLog build() {
    return new StuckLog(
        new JsonMapper(),
        new FakeClock(),
        new RecordPaths(new Layout(root, root.resolve("state.json"))));
  }
}
