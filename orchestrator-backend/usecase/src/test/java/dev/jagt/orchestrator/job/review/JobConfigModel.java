package dev.jagt.orchestrator.job.review;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.KeptNumbers;
import dev.jagt.orchestrator.service.master.ActStops;
import dev.jagt.orchestrator.service.master.ActStrikeRecord;
import dev.jagt.orchestrator.service.master.BrakeStops;
import dev.jagt.orchestrator.service.master.MasterBrake;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.testing.FakeAgentRuntime;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeConfigInputs;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;

record JobConfigModel(
    OrchestratorPaths paths, FakeAgentRuntime runtime, FlowRules rules, ConfigService config) {

  static JobConfigModel of(JobStageModel stage, FakeClock clock) {
    Path root = stage.root();
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withData(root.toString())
                .withStateFile(root.resolve("state.json").toString())
                .withConfigFile(root.resolve("jagt.yml").toString()),
            FakeHost.machine());
    FakeAgentRuntime runtime = new FakeAgentRuntime(stage.sessionLog());
    FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));
    ConfigService config =
        new ConfigService(
            new ConfigSource(paths, new FakeConfigInputs()),
            new ActStops(
                new MasterBrake(
                    paths.markerPaths(),
                    new ActStrikeRecord(paths.markerPaths()),
                    mock(BrakeStops.class)),
                new BoardStop(paths.markerPaths(), clock)),
            new Checkers(new TaskChart(Composition.builtIn())),
            new KeptNumbers(new ReachLedger()));
    return new JobConfigModel(paths, runtime, rules, config);
  }
}
