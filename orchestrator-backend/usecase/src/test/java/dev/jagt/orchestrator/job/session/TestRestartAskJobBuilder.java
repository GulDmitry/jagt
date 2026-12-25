package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;

import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.time.Clock;
import lombok.With;

@With
public record TestRestartAskJobBuilder(Path root) {

  public static TestRestartAskJobBuilder restartAskJob() {
    return new TestRestartAskJobBuilder(Path.of("/state"));
  }

  public RestartAskJob build(
      SessionActivity activity,
      AgentPresence presence,
      StepRelay relay,
      Clock clock,
      FakeJobFaults faults) {
    return new RestartAskJob(
        activity,
        presence,
        relay,
        new AliveStamp(
            new AliveFile(orchestratorPaths().withRoot(root).build().markerPaths()), clock),
        faults);
  }
}
