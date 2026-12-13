package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

record DeployCheckWorldModel(
    DeployPipelines.Reading green,
    ConfigService config,
    StepRelay relay,
    StepStanding stepStanding,
    DeployPipelines pipelines,
    StateService state,
    DeployCheckJob job) {

  static DeployCheckWorldModel of(Path root) {
    ConfigService config = Mockito.mock(ConfigService.class);
    StepRelay relay = Mockito.mock(StepRelay.class);
    StepStanding stepStanding = Mockito.mock(StepStanding.class);
    DeployPipelines pipelines = Mockito.mock(DeployPipelines.class);
    StateService state = stateService().withRoot(root).build();
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("proj", new ProjectConfig("/repo", "origin/main", "dev", List.of()))));
    return new DeployCheckWorldModel(
        new DeployPipelines.Reading(DeployPipelines.Kind.GREEN, "", "", "", List.of()),
        config,
        relay,
        stepStanding,
        pipelines,
        state,
        TestDeployCheckJobBuilder.deployCheckJob()
            .withRoot(root)
            .build(state, config, new StepDoors(relay, stepStanding), pipelines));
  }

  void runJob() {
    job.runOn(state.tasks());
  }

  Deployment deployment() {
    return Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment());
  }

  void pipelineReads(DeployPipelines.Reading first, DeployPipelines.Reading... followed) {
    Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
        .thenReturn(first, followed);
  }

  void sessionAcceptsDeploy() {
    Mockito.when(
            relay.relay(
                ArgumentMatchers.eq("ABC-42"),
                ArgumentMatchers.eq(Step.DEPLOY),
                ArgumentMatchers.anyString(),
                ArgumentMatchers.eq(StepRelay.Delivery.CONTEXT),
                ArgumentMatchers.any(SessionStanding.class)))
        .thenReturn(true);
  }

  void verifyNothingRelayed() {
    Mockito.verify(relay, Mockito.never())
        .relay(
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(Step.class),
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(StepRelay.Delivery.class),
            ArgumentMatchers.any(SessionStanding.class));
  }

  void verifyDeployRelayed(String containing) {
    Mockito.verify(relay)
        .relay(
            ArgumentMatchers.eq("ABC-42"),
            ArgumentMatchers.eq(Step.DEPLOY),
            ArgumentMatchers.contains(containing),
            ArgumentMatchers.eq(StepRelay.Delivery.CONTEXT),
            ArgumentMatchers.any(SessionStanding.class));
  }

  DeployPipelines.Reading running() {
    return new DeployPipelines.Reading(
        DeployPipelines.Kind.WAITING, "proj 01234567: pipeline running", "", "", List.of());
  }
}
