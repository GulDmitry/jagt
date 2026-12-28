package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestActStrikeRecordBuilder.actStrikeRecord;
import static dev.jagt.orchestrator.service.TestConfigPathsBuilder.configPaths;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.master.TestBrakeStopsBuilder.brakeStops;

import dev.jagt.orchestrator.service.master.MasterBrake;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import lombok.With;

@With
public record TestMasterBrakeBuilder(Path root) {

  public static TestMasterBrakeBuilder masterBrake() {
    return new TestMasterBrakeBuilder(Path.of("/state"));
  }

  public MasterBrake build() {
    return new MasterBrake(
        configPaths().withRoot(root).build().markerPaths(),
        actStrikeRecord().withRoot(root).build(),
        brakeStops().build(stateService().withRoot(root).build(), new FakeClock()));
  }
}
