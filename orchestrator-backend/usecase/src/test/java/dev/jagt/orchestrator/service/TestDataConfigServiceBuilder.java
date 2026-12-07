package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestKeptNumbersBuilder.keptNumbers;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.service.master.ActStops;
import java.nio.file.Path;

record TestDataConfigServiceBuilder(
    Path root, AgentRuntime runtime, ActStops stops, KeptNumbers numbers) {

  TestDataConfigServiceBuilder(Path root, AgentRuntime runtime, ActStops stops) {
    this(root, runtime, stops, keptNumbers().build());
  }

  ConfigService build() {
    return new ConfigService(
        new TestDataConfigSourceBuilder(root).build(),
        runtime,
        stops,
        new Checkers(new TaskChart(Composition.builtIn())),
        numbers);
  }
}
