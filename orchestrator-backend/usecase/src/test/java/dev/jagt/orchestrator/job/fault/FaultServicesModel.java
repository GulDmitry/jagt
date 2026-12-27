package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.job.TestAgentStatusReportsBuilder.agentStatusReports;
import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.job.refine.RefineJob;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.service.round.RoundOutcome;
import dev.jagt.orchestrator.service.round.RoundRecord;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.testing.FakeAgentRuntime;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

final class FaultServicesModel {

  private final Path root;
  private final FaultSceneModel scene;
  private final FaultPortsModel ports;
  private final FaultJobModel jobs;
  private final RefineJob refine;
  private @Nullable FaultStackModel current;

  FaultServicesModel(Path root, FaultSceneModel scene, FaultPortsModel ports) {
    this.root = root;
    this.scene = scene;
    this.ports = ports;
    jobs = new FaultJobModel(root, scene, ports);
    refine = new FaultRefineModel(root).build(scene.clock());
  }

  RefineJob refine() {
    return refine;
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
                  + "  notifications:\n"
                  + "    channels:\n"
                  + "      team: { kind: fake }\n"
                  + "    points:\n"
                  + "      request-opened: [ { channel: team, title: t, text: x } ]\n"
                  + "      checks-green: [ { channel: team, title: t, text: x } ]\n"
                  + "      checks-failed: [ { channel: team, title: t, text: x } ]\n"
                  + "      approved: [ { channel: team, title: t, text: x } ]\n"
                  + "      deployed: [ { channel: team, title: t, text: x } ]\n"
                  + "      merged: [ { channel: team, title: t, text: x } ]\n"
                  + "      done: [ { channel: team, title: t, text: x } ]\n"
                  + "      stopped: [ { channel: team, title: t, text: x } ]\n"
                  + "  projects:\n"
                  + "    proj: { path: "
                  + root
                  + ", baseBranch: origin/main }\n")
          .build(new FakeAgentRuntime(root.resolve("session.log")));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write the config under " + root, e);
    }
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
        taskStops().withRoot(root).rounds(state, clock),
        new FaultEngineModel(scene, ports).build(state, config, stops),
        jobs.build(state, config, stops, flowReports().reconciliations(state, clock)));
  }
}
