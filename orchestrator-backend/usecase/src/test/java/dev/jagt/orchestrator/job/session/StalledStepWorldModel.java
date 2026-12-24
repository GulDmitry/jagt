package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.repo.TestRequestLabellingBuilder.requestLabelling;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.journal.StopLog;
import dev.jagt.orchestrator.service.stop.StopAnnouncements;
import dev.jagt.orchestrator.service.stop.StopEndings;
import dev.jagt.orchestrator.service.stop.StopPolicy;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import lombok.Getter;
import tools.jackson.databind.json.JsonMapper;

/** One task stopped because its step never landed on the session. */
@Getter
public final class StalledStepWorldModel {

  private final StateService state;
  private final TaskStops stops;
  private final StopEndings endings;

  public StalledStepWorldModel(Path root) {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    stops =
        new TaskStops(
            new StopPolicy(
                _ -> Arbiter.Profile.OFF,
                ConfigFile.defaults()::loopBreakerOrDefault,
                new StopAnnouncements(
                    new StopLog(new JsonMapper(), paths.recordPaths()),
                    requestLabelling().build())),
            state,
            Clock.fixed(Instant.ofEpochMilli(100_000_000), ZoneOffset.UTC),
            new FlowRules(new TaskChart(Composition.builtIn())));
    endings =
        new StopEndings(state, Clock.fixed(Instant.ofEpochMilli(100_000_000), ZoneOffset.UTC));
    stops.stop("ABC-42", TaskStop.Trigger.UNDELIVERED, "the step could not be told to the session");
  }
}
