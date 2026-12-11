package dev.jagt.orchestrator.job.checker.workspace;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;

public record TestWorkspacePathsBuilder() {

  public static TestWorkspacePathsBuilder workspacePaths() {
    return new TestWorkspacePathsBuilder();
  }

  public OrchestratorPaths build(Path dir) {
    return new OrchestratorPaths(
        OrchestratorProperties.defaults()
            .withRoot(dir.toString())
            .withData(dir.resolve("data").toString()),
        FakeHost.machine());
  }
}
