package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestActStopsBuilder.actStops;
import static dev.jagt.orchestrator.service.TestConfigSourceBuilder.configSource;
import static dev.jagt.orchestrator.service.TestKeptNumbersBuilder.keptNumbers;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.task.observe.Reading;
import lombok.With;

@With
public record TestFixedConfigServiceBuilder(ConfigFile config) {

  public static TestFixedConfigServiceBuilder fixedConfigService() {
    return new TestFixedConfigServiceBuilder(ConfigFile.defaults());
  }

  public ConfigService build() {
    return new ConfigService(
        configSource().build(),
        _ -> new Reading.Gone<>(),
        actStops().build(),
        new Checkers(new TaskChart(Composition.builtIn())),
        keptNumbers().build()) {
      @Override
      public ConfigFile load() {
        return config;
      }
    };
  }
}
