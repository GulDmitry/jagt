package dev.jagt.orchestrator.service.stop;

import static dev.jagt.orchestrator.service.repo.TestRequestLabellingBuilder.requestLabelling;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.journal.StopLog;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Clock;
import lombok.With;
import tools.jackson.databind.json.JsonMapper;

@With
public record TestTaskStopsBuilder(Path root, Arbiter.Profile profile) {

  public static TestTaskStopsBuilder taskStops() {
    return new TestTaskStopsBuilder(Path.of("/state"), Arbiter.Profile.OFF);
  }

  public TaskStops build(StateService state, Clock clock) {
    return new TaskStops(
        policy(), state, clock, new FlowRules(new TaskChart(Composition.builtIn())));
  }

  public StopEndings endings(StateService state, Clock clock) {
    return new StopEndings(state, clock);
  }

  public StopLifts lifts(StateService state, Clock clock) {
    return new StopLifts(policy(), state, clock);
  }

  public RoundVerdicts rounds(StateService state, Clock clock) {
    return new RoundVerdicts(build(state, clock), policy(), state, clock);
  }

  public StopDoors doors(StateService state, Clock clock) {
    return doors(state, clock, rounds(state, clock));
  }

  public StopDoors doors(StateService state, Clock clock, RoundVerdicts rounds) {
    return new StopDoors(
        build(state, clock),
        endings(state, clock),
        lifts(state, clock),
        rounds,
        new OwedStops(state, clock));
  }

  private StopPolicy policy() {
    return new StopPolicy(
        _ -> profile,
        ConfigFile.defaults()::loopBreakerOrDefault,
        new StopAnnouncements(
            new StopLog(
                new JsonMapper(),
                new OrchestratorPaths(
                        OrchestratorProperties.defaults()
                            .withRoot(root.toString())
                            .withData(root.toString()),
                        FakeHost.machine())
                    .recordPaths()),
            requestLabelling().build()));
  }
}
