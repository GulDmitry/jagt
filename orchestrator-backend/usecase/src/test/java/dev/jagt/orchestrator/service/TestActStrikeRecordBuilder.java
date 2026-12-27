package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestConfigPathsBuilder.configPaths;

import dev.jagt.orchestrator.service.master.ActStrikeRecord;
import java.nio.file.Path;
import lombok.With;

@With
public record TestActStrikeRecordBuilder(Path root) {

  public static TestActStrikeRecordBuilder actStrikeRecord() {
    return new TestActStrikeRecordBuilder(Path.of("/state"));
  }

  public ActStrikeRecord build() {
    return new ActStrikeRecord(configPaths().withRoot(root).build().markerPaths());
  }
}
