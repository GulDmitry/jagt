package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployCheckTaskBuilder.deployCheckTask;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.deploy.TestDeployCheckJobBuilder.deployCheckJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeployCheckJobRestartTest {

  private static final DeployPipelines.Reading GREEN =
      new DeployPipelines.Reading(DeployPipelines.Kind.GREEN, "", "", "", List.of());

  private final ConfigService config = mock(ConfigService.class);
  private final SessionRelay sessions = mock(SessionRelay.class);
  private final SessionTyping typing = mock(SessionTyping.class);
  private final DeployPipelines pipelines = mock(DeployPipelines.class);

  @TempDir private Path root;

  private StateService state;

  @BeforeEach
  void givenProjectConfiguredOverAnEmptyState() {
    state = stateService().withRoot(root).build();
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("proj", new ProjectConfig("/repo", "origin/main", "dev", List.of()))));
  }

  @Test
  void asksOncePerDeployThoughAnotherRelayFollowedAndJagtRestarted() throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    state.putTask("ABC-42", deployCheckTask().build());
    when(pipelines.read(eq("ABC-42"), any())).thenReturn(GREEN);
    StepDoors firstSteps =
        stepRelay().withRoot(root).doors(state, sessions, typing, new FakeClock());
    deployCheckJob()
        .withRoot(root)
        .build(state, config, firstSteps, pipelines)
        .runOn(state.tasks());
    firstSteps
        .relay()
        .relay(
            "ABC-42",
            Step.ANSWERED,
            "The Master answered your question, standing in for the human:\nyes",
            StepRelay.Delivery.CONTEXT,
            firstSteps.standing().standing("ABC-42"));
    StateService restarted = stateService().withRoot(root).build();
    StepDoors restartedSteps =
        stepRelay().withRoot(root).doors(restarted, sessions, typing, new FakeClock());

    deployCheckJob()
        .withRoot(root)
        .build(restarted, config, restartedSteps, pipelines)
        .runOn(restarted.tasks());

    verify(sessions, times(1)).writeTaskContext(eq("ABC-42"), contains("ABC-42 is deployed"));
  }
}
