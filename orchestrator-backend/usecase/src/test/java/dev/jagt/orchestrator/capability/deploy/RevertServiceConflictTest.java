package dev.jagt.orchestrator.capability.deploy;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class RevertServiceConflictTest {

  @TempDir private Path root;
  private RevertWorldModel world;

  @BeforeEach
  void everyProjectDeploysOntoDev() {
    world = RevertWorldModel.of(root);
  }

  @Nested
  class ApiLandedAndWebConflicted {

    @BeforeEach
    void webMergeLeftHalfMerge() {
      world
          .state()
          .putTask(
              "ABC-1",
              TestDeployTaskBuilder.apiAndWebTask()
                  .withStatus(TaskStatus.DEPLOY_CONFLICT)
                  .withDeployment(TestDeploymentBuilder.apiMergedAndWebConflicted().build())
                  .build());
    }

    @Test
    void discardsTheHalfMergeTheConflictLeftWhenTheDeployIsRevertedFromIt() {
      Mockito.when(
              world
                  .gitRevert()
                  .revertMergeAndPush(
                      Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of()))
          .thenReturn("beef00991122");

      world.service().revert("a1");

      Mockito.verify(world.deployLeftovers()).discardDeploy(Path.of("/repo/web"), "ABC-1");
    }

    @Test
    void keepsTheConflictWaitingWhenTheRevertOfWhatLandedIsRefused() {
      Mockito.doThrow(new IllegalStateException("the revert conflicts"))
          .when(world.gitRevert())
          .revertMergeAndPush(Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of());

      Assertions.assertThatThrownBy(() -> world.service().revert("a1"))
          .hasMessage("the revert conflicts");
      Mockito.verify(world.deployLeftovers(), Mockito.never())
          .discardDeploy(ArgumentMatchers.any(), ArgumentMatchers.anyString());
    }
  }

  @Nested
  class OneProjectConflicted {

    @Test
    void discardsTheConflictedMergeAndLandsTheUndoWhenNothingHadLanded() {
      world
          .state()
          .putTask(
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

      Outcome outcome = world.service().revert("a1");

      Mockito.verify(world.deployLeftovers()).discardDeploy(Path.of("/repo"), "ABC-1");
      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.stamp()).contains("discarded the conflicted merge into dev");
    }

    @Test
    void discardsTheConflictedMergeOfSecondDeployAfterRevertingTheFirst() {
      world
          .state()
          .putTask(
              "ABC-1",
              TestDeployTaskBuilder.projectTask()
                  .withStatus(TaskStatus.DEPLOY_CONFLICT)
                  .withDeployment(
                      TestDeploymentBuilder.projectMergedAndConflictedBy(Deployment.Cause.MERGE)
                          .build())
                  .build());
      Mockito.when(
              world
                  .gitRevert()
                  .revertMergeAndPush(Path.of("/repo"), "ABC-1", "dev", "cafebabe1234", List.of()))
          .thenReturn("beef00991122");

      world.service().revert("a1");

      Mockito.verify(world.deployLeftovers()).discardDeploy(Path.of("/repo"), "ABC-1");
    }

    @Test
    void refusesToRevertWhilePathsAreStillUnmergedNamingThemAndPushesNothing() {
      world
          .state()
          .putTask(
              "ABC-1",
              TestDeployTaskBuilder.projectTask()
                  .withStatus(TaskStatus.DEPLOY_CONFLICT)
                  .withDeployment(
                      TestDeploymentBuilder.projectMergedAndConflictedBy(Deployment.Cause.REVERT)
                          .build())
                  .build());
      Mockito.when(world.revertState().revertUnmerged(Path.of("/repo"), "ABC-1"))
          .thenReturn("src/A.java\nsrc/B.java");

      Assertions.assertThatThrownBy(() -> world.service().revert("a1"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("src/A.java src/B.java");
      Mockito.verify(world.gitRevert(), Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
      Assertions.assertThat(
              Objects.requireNonNull(world.state().task("ABC-1").orElseThrow().work().deployment())
                  .conflictedTarget())
          .isPresent();
    }
  }
}
