package dev.jagt.orchestrator.service.journal;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.nio.file.Path;
import lombok.With;
import tools.jackson.databind.json.JsonMapper;

@With
public record TestStopLogBuilder(Path root) {

  public static TestStopLogBuilder stopLog(Path root) {
    return new TestStopLogBuilder(root);
  }

  public StopLog build() {
    return new StopLog(
        new JsonMapper(), new RecordPaths(new Layout(root, root.resolve("state.json"))));
  }
}
