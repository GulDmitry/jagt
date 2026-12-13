package dev.jagt.orchestrator.startup;

import static dev.jagt.orchestrator.service.TestActStopsBuilder.actStops;
import static dev.jagt.orchestrator.service.TestConfigPathsBuilder.configPaths;
import static dev.jagt.orchestrator.service.TestKeptNumbersBuilder.keptNumbers;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.testing.FakeConfigInputs;
import java.nio.file.Path;
import lombok.With;

@With
public record StartupConfigWorldModel(Path root) {

  public static StartupConfigWorldModel startupConfig() {
    return new StartupConfigWorldModel(Path.of("/state"));
  }

  public OrchestratorPaths paths() {
    return configPaths().withRoot(root).build();
  }

  public ConfigService build(AgentTranscript transcript) {
    return new ConfigService(
        new ConfigSource(paths(), new FakeConfigInputs()),
        transcript,
        actStops().withRoot(root).build(),
        new Checkers(new TaskChart(Composition.builtIn())),
        keptNumbers().build());
  }
}
