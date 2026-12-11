package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.capability.deploy.TestDeployProjectsBuilder.deployProjects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.git.DeployLeftovers;
import dev.jagt.orchestrator.service.git.GitRevert;
import dev.jagt.orchestrator.service.git.RevertState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class RevertServiceConflictTest {

  @TempDir private Path root;
  private final ConfigService config = Mockito.mock(ConfigService.class);
  private final DeployLeftovers deployLeftovers = Mockito.mock(DeployLeftovers.class);
  private final GitRevert gitRevert = Mockito.mock(GitRevert.class);
  private final RevertState revertState = Mockito.mock(RevertState.class);
  private final ConfigFile projects = deployProjects().build();
  private final GitCaseFacts facts = Mockito.mock(GitCaseFacts.class);
  private final GitCaseFacts.Candidate listed =
      new GitCaseFacts.Candidate("aaaaaaaa1111", "2026-11-01", "Merge ABC-1");
  private StateService state;
  private RevertService service;

  @BeforeEach
  void everyProjectDeploysOntoDev() {
    state = stateService().withRoot(root).build();
    Mockito.doAnswer(_ -> projects).when(config).load();
    Mockito.doAnswer(call -> projects.projects().get(call.getArgument(0, String.class)))
        .when(config)
        .project(ArgumentMatchers.anyString());
    service =
        new RevertService(
            state,
            new DeployTargets(config),
            new RevertRunner(state, deployLeftovers, gitRevert, new FakeClock()),
            revertState,
            facts);
    Mockito.when(facts.picked(List.of(listed), "aaaaaaa")).thenReturn(Optional.of(listed));
    Mockito.when(
            gitRevert.revertMergeAndPush(
                ArgumentMatchers.any(),
                ArgumentMatchers.eq("ABC-1"),
                ArgumentMatchers.eq("dev"),
                ArgumentMatchers.eq("aaaaaaaa1111"),
                ArgumentMatchers.anyList()))
        .thenReturn("rev1234567");
  }

  @Nested
  class ApiLandedAndWebConflicted {

    @BeforeEach
    void webMergeLeftHalfMerge() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.apiAndWebTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withDeployment(TestDeploymentBuilder.apiMergedAndWebConflicted().build())
              .build());
    }

    @Test
    void discardsTheHalfMergeTheConflictLeftWhenTheDeployIsRevertedFromIt() {
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of()))
          .thenReturn("beef00991122");

      service.revert("a1");

      Mockito.verify(deployLeftovers).discardDeploy(Path.of("/repo/web"), "ABC-1");
    }

    @Test
    void keepsTheConflictWaitingWhenTheRevertOfWhatLandedIsRefused() {
      Mockito.doThrow(new IllegalStateException("the revert conflicts"))
          .when(gitRevert)
          .revertMergeAndPush(Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of());

      Assertions.assertThatThrownBy(() -> service.revert("a1")).hasMessage("the revert conflicts");
      Mockito.verify(deployLeftovers, Mockito.never())
          .discardDeploy(ArgumentMatchers.any(), ArgumentMatchers.anyString());
    }
  }

  @Nested
  class OneProjectConflicted {

    @Test
    void discardsTheConflictedMergeAndLandsTheUndoWhenNothingHadLanded() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
              .ticket(tb -> tb.alias("a1"))
              .work(wb ->
                  wb.deployment(
                      TestDeploymentBuilder.deployment()
                          .withAt(0)
                          .withTargets(
                              List.of(
                                  Deployment.Target.of("proj", "dev")
                                      .withConflict(Conflict.of(Deployment.Cause.MERGE, 1))))
                          .build()))
              .build());

      Outcome outcome = service.revert("a1");

      Mockito.verify(deployLeftovers).discardDeploy(Path.of("/repo"), "ABC-1");
      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.stamp()).contains("discarded the conflicted merge into dev");
    }

    @Test
    void discardsTheConflictedMergeOfSecondDeployAfterRevertingTheFirst() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.projectTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withDeployment(
                  TestDeploymentBuilder.projectMergedAndConflictedBy(Deployment.Cause.MERGE)
                      .build())
              .build());
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  Path.of("/repo"), "ABC-1", "dev", "cafebabe1234", List.of()))
          .thenReturn("beef00991122");

      service.revert("a1");

      Mockito.verify(deployLeftovers).discardDeploy(Path.of("/repo"), "ABC-1");
    }

    @Test
    void refusesToRevertWhilePathsAreStillUnmergedNamingThemAndPushesNothing() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.projectTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withDeployment(
                  TestDeploymentBuilder.projectMergedAndConflictedBy(Deployment.Cause.REVERT)
                      .build())
              .build());
      Mockito.when(revertState.revertUnmerged(Path.of("/repo"), "ABC-1"))
          .thenReturn("src/A.java\nsrc/B.java");

      Assertions.assertThatThrownBy(() -> service.revert("a1"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("src/A.java src/B.java");
      Mockito.verify(gitRevert, Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
      Assertions.assertThat(
              Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
                  .conflictedTarget())
          .isPresent();
    }
  }
}
