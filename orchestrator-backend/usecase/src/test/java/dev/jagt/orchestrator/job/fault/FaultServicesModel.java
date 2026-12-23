package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.job.TestAgentStatusReportsBuilder.agentStatusReports;
import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;

import dev.jagt.orchestrator.capability.deploy.DeployCapability;
import dev.jagt.orchestrator.capability.done.DoneCapability;
import dev.jagt.orchestrator.capability.ship.ShipCapability;
import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FactSources;
import dev.jagt.orchestrator.flow.FlowEngine;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.RoundOutcome;
import dev.jagt.orchestrator.service.RoundRecord;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeAgentPresence;
import dev.jagt.orchestrator.testing.FakeAgentRuntime;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

final class FaultServicesModel {

  private final Path root;
  private final FaultSceneModel scene;
  private final FaultPortsModel ports;
  private final FaultJobModel jobs;
  private @Nullable FaultStackModel current;

  FaultServicesModel(Path root, FaultSceneModel scene, FaultPortsModel ports) {
    this.root = root;
    this.scene = scene;
    this.ports = ports;
    jobs = new FaultJobModel(root, scene, ports);
  }

  FaultStackModel current() {
    return Objects.requireNonNull(current);
  }

  void begin(StateService state) {
    current = built(state);
    current.jobs().points().run();
  }

  void restart() {
    begin(stateService().withRoot(root).build());
  }

  private ConfigService config() {
    try {
      return configService()
          .withRoot(root)
          .withYaml(
              "orchestrator:\n"
                  + "  roles:\n"
                  + "    master: { mode: act, mine: [] }\n"
                  + "  tracker: { mode: close, workflow: fake, doneStatus: Done }\n"
                  + "  projects:\n"
                  + "    proj: { path: "
                  + root
                  + ", baseBranch: origin/main }\n")
          .build(new FakeAgentRuntime(root.resolve("session.log")));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write the config under " + root, e);
    }
  }

  private FlowEngine engine(StateService state) {
    return new FlowEngine(
        state,
        new Capabilities(
            List.of(
                new ShipCapability(ports.getShips()),
                new DeployCapability(ports.getDeploys()),
                new DoneCapability(
                    ports.getRetirement(),
                    ports.getFinished(),
                    ports.getArtifacts(),
                    ports.getFolders())),
            List.of()),
        new FactSources(
            new FakeAgentPresence(),
            _ -> false,
            _ -> Optional.empty(),
            _ -> false,
            () -> ActionOrigin.BOARD,
            _ -> Optional.empty(),
            _ -> Facts.Reach.defaults()),
        scene.clock(),
        new FlowRules(new TaskChart(Composition.builtIn())));
  }

  private FaultStackModel built(StateService state) {
    var clock = scene.clock();
    FlowReports flow = flowReports().build(state, clock);
    StandingClaims claims = flowReports().claims(state, clock);
    ConfigService config = config();
    TaskStops stops = taskStops().withRoot(root).build(state, clock);
    AgentStatusReports reports =
        agentStatusReports().build(state, flow, ports.getWorktrees(), config);
    InfraWaitProperties waits = InfraWaitProperties.defaults();
    RedCauses causes =
        new RedCauses(
            ports.getCodeHost(),
            new InfraRetries(state, waits, clock),
            new InfraRetryReads(state),
            waits);
    return new FaultStackModel(
        state,
        reports,
        claims,
        new ReviewRound(ports.getReader(), ports.getCodeHost(), new ReachLedger()),
        new RoundOutcome(new RoundRecord(state, clock, causes), ports.getRelay(), config),
        engine(state),
        jobs.build(state, config, stops, flowReports().reconciliations(state, clock)));
  }
}
