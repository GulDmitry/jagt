package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployCheckTaskBuilder.deployCheckTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class DeployCheckJobTest {

  private static final DeployPipelines.Reading GREEN =
      new DeployPipelines.Reading(DeployPipelines.Kind.GREEN, "", "", "", List.of());

  private final ConfigService config = Mockito.mock(ConfigService.class);
  private final StepRelay relay = Mockito.mock(StepRelay.class);
  private final StepStanding stepStanding = Mockito.mock(StepStanding.class);
  private final DeployPipelines pipelines = Mockito.mock(DeployPipelines.class);

  @TempDir private Path root;

  private StateService state;
  private DeployCheckJob job;

  @BeforeEach
  void givenProjectConfiguredOverAnEmptyState() {
    state = stateService().withRoot(root).build();
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("proj", new ProjectConfig("/repo", "origin/main", "dev", List.of()))));
    job =
        TestDeployCheckJobBuilder.deployCheckJob()
            .withRoot(root)
            .build(state, config, new StepDoors(relay, stepStanding), pipelines);
  }

  @Test
  void asksNothingWhileTheFixOfFailedCheckIsUnderway() {
    state.putTask("ABC-42", deployCheckTask().withStatus(TaskStatus.IN_PROGRESS).build());

    job.runOn(state.tasks());

    Mockito.verify(relay, Mockito.never())
        .relay(
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(Step.class),
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(StepRelay.Delivery.class),
            ArgumentMatchers.any(SessionStanding.class));
    Mockito.verify(pipelines, Mockito.never())
        .read(ArgumentMatchers.anyString(), ArgumentMatchers.any());
    assertThat(state.task("ABC-42").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void asksNothingOfDeployedTaskWhoseDeployLeftNoCommit() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    job.runOn(state.tasks());

    Mockito.verify(relay, Mockito.never())
        .relay(
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(Step.class),
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(StepRelay.Delivery.class),
            ArgumentMatchers.any(SessionStanding.class));
  }

  @Test
  void readsNoPipelineAgainForDeployWhoseCheckWasAlreadyAsked() {
    TaskState deployed = deployCheckTask().build();
    state.putTask(
        "ABC-42",
        deployed.withWork(w ->
            w.withDeployment(
                Objects.requireNonNull(deployed.work().deployment())
                    .withAskedDigest(
                        Turn.digestOf("ABC-42 is deployed:\n- proj: 01234567 on dev")))));

    job.runOn(state.tasks());

    Mockito.verifyNoInteractions(relay);
    Mockito.verify(pipelines, Mockito.never())
        .read(ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  @Test
  void decidesDeployAskedAboutBeforeItsGreenReadWasRecorded() {
    TaskState deployed = deployCheckTask().build();
    state.putTask(
        "ABC-42",
        deployed.withWork(w ->
            w.withDeployment(
                Objects.requireNonNull(deployed.work().deployment())
                    .withAskedDigest(
                        Turn.digestOf("ABC-42 is deployed:\n- proj: 01234567 on dev")))));

    job.runOn(state.tasks());

    assertThat(
            Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                .undecided())
        .isFalse();
  }

  @Test
  void recordsNoGreenReadWhereTheFixLandedOnTheDeployBranchWhileThePipelineWasRead() {
    TaskState deployed = deployCheckTask().build();
    Deployment landed = Objects.requireNonNull(deployed.work().deployment());
    state.putTask("ABC-42", deployed);
    Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
        .thenAnswer(_ -> {
          state.putTask(
              "ABC-42",
              deployed.withWork(w ->
                  w.withDeployment(
                      landed.withTarget("proj", target -> target.withFix("fedcba9876543210")))));
          return GREEN;
        });

    job.runOn(state.tasks());

    assertThat(
            Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                .undecided())
        .isTrue();
  }
}
