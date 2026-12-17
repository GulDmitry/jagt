package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;

record TestDataPathsBuilder(Path root) {

  OrchestratorPaths build() {
    return new OrchestratorPaths(
        OrchestratorProperties.defaults()
            .withRoot(root.toString())
            .withData(root.toString())
            .withConfigFile(root.resolve("jagt.yml").toString())
            .withStateFile(root.resolve("state.json").toString()),
        FakeHost.machine());
  }
}
