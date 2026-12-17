package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.capability.deploy.TestDeployProjectsBuilder.deployProjects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.git.DeployLeftovers;
import dev.jagt.orchestrator.service.git.GitRevert;
import dev.jagt.orchestrator.service.git.RevertState;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

record RevertWorldModel(
    ConfigService config,
    DeployLeftovers deployLeftovers,
    GitRevert gitRevert,
    RevertState revertState,
    GitCaseFacts facts,
    StateService state,
    RevertService service) {

  static RevertWorldModel of(Path root) {
    final ConfigService config = Mockito.mock(ConfigService.class);
    final DeployLeftovers deployLeftovers = Mockito.mock(DeployLeftovers.class);
    final GitRevert gitRevert = Mockito.mock(GitRevert.class);
    final RevertState revertState = Mockito.mock(RevertState.class);
    final GitCaseFacts facts = Mockito.mock(GitCaseFacts.class);
    final StateService state = stateService().withRoot(root).build();
    final RevertWorldModel world =
        new RevertWorldModel(
            config,
            deployLeftovers,
            gitRevert,
            revertState,
            facts,
            state,
            new RevertService(
                state,
                new DeployTargets(config),
                new RevertRunner(state, deployLeftovers, gitRevert, new FakeClock()),
                revertState,
                facts));
    world.deployingWith(deployProjects().build());
    Mockito.when(facts.picked(List.of(world.listed()), "aaaaaaa"))
        .thenReturn(Optional.of(world.listed()));
    Mockito.when(
            gitRevert.revertMergeAndPush(
                ArgumentMatchers.any(),
                ArgumentMatchers.eq("ABC-1"),
                ArgumentMatchers.eq("dev"),
                ArgumentMatchers.eq("aaaaaaaa1111"),
                ArgumentMatchers.anyList()))
        .thenReturn("rev1234567");
    return world;
  }

  void deployingWith(ConfigFile projects) {
    Mockito.doAnswer(_ -> projects).when(config).load();
    Mockito.doAnswer(call -> projects.projects().get(call.getArgument(0, String.class)))
        .when(config)
        .project(ArgumentMatchers.anyString());
  }

  GitCaseFacts.Candidate listed() {
    return new GitCaseFacts.Candidate("aaaaaaaa1111", "2026-11-01", "Merge ABC-1");
  }
}
