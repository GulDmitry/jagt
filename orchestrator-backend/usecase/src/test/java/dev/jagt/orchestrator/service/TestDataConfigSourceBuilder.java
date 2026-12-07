package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.testing.FakeConfigInputs;
import java.nio.file.Path;

record TestDataConfigSourceBuilder(Path root) {

  ConfigSource build() {
    return new ConfigSource(new TestDataPathsBuilder(root).build(), new FakeConfigInputs());
  }
}
