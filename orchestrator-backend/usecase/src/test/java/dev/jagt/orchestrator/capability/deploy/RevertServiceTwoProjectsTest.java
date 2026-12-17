package dev.jagt.orchestrator.capability.deploy;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.git.RevertConflictException;
import dev.jagt.orchestrator.task.TaskStatus;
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

class RevertServiceTwoProjectsTest {

  @TempDir private Path root;
  private RevertWorldModel world;

  @BeforeEach
  void everyProjectDeploysOntoDev() {
    world = RevertWorldModel.of(root);
  }

  @Nested
  class ApiAndWebLanded {

    @BeforeEach
    void bothMergesWereRecorded() {
      world
          .state()
          .putTask(
              "ABC-1",
              TestDeployTaskBuilder.apiAndWebTask().withStatus(TaskStatus.DEPLOYED).build());
      world
          .state()
          .updateTask(
              "ABC-1",
              t ->
                  t.withWork(w ->
                      w.withDeployment(
                          TestDeploymentBuilder.deployment()
                              .withTargets(
                                  List.of(
                                      Deployment.Target.of("api", "dev").withMerge("cafebabe1234"),
                                      Deployment.Target.of("web", "dev").withMerge("f00dfeed5678")))
                              .build())));
    }

    @Test
    void undoesTheRepositoriesInReverseOrderAndForgetsEachMergeItTookOut() {
      Mockito.when(
              world
                  .gitRevert()
                  .revertMergeAndPush(
                      ArgumentMatchers.any(),
                      ArgumentMatchers.anyString(),
                      ArgumentMatchers.anyString(),
                      ArgumentMatchers.anyString(),
                      ArgumentMatchers.anyList()))
          .thenReturn("beef00991122");

      Outcome outcome = world.service().revert("a1");

      var undone = Mockito.inOrder(world.gitRevert(), world.revertState());
      undone
          .verify(world.gitRevert())
          .revertMergeAndPush(Path.of("/repo/web"), "ABC-1", "dev", "f00dfeed5678", List.of());
      undone
          .verify(world.gitRevert())
          .revertMergeAndPush(Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of());
      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message())
          .contains("reverted web on dev", "api on dev", "REVERTED");
      Assertions.assertThat(
              Objects.requireNonNull(world.state().task("ABC-1").orElseThrow().work().deployment())
                  .targets())
          .extracting(target -> target.landing().merge())
          .containsOnlyNulls();
    }

    @Test
    void refusesTheUndoAsHalfDoneWhenOneRepositoryCouldNotBeReverted() {
      Mockito.when(
              world
                  .gitRevert()
                  .revertMergeAndPush(
                      Path.of("/repo/web"), "ABC-1", "dev", "f00dfeed5678", List.of()))
          .thenReturn("beef00991122");
      Mockito.doThrow(new PortFailure("the revert conflicts with work done there since the deploy"))
          .when(world.gitRevert())
          .revertMergeAndPush(Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of());

      Outcome outcome = world.service().revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
      Assertions.assertThat(outcome.message())
          .contains("reverted web on dev", "api still live on dev");
      Assertions.assertThat(outcome.stamp())
          .contains("reverted web on dev", "api still live on dev");
      Assertions.assertThat(
              Objects.requireNonNull(world.state().task("ABC-1").orElseThrow().work().deployment())
                  .targets())
          .extracting(target -> target.landing().merge())
          .containsExactly("cafebabe1234", null);
    }

    @Test
    void doesNotRevertAgainTheRepositoryThatWasRevertedBeforeAnotherConflicted() {
      world
          .state()
          .updateTask(
              "ABC-1",
              t ->
                  t.withWork(w ->
                      w.withDeployment(Objects.requireNonNull(t.work().deployment()).withAt(2))));
      Mockito.when(
              world
                  .gitRevert()
                  .revertMergeAndPush(
                      ArgumentMatchers.eq(Path.of("/repo/web")),
                      ArgumentMatchers.eq("ABC-1"),
                      ArgumentMatchers.eq("dev"),
                      ArgumentMatchers.eq("f00dfeed5678"),
                      ArgumentMatchers.anyList()))
          .thenReturn("beef00991122");
      Mockito.when(
              world
                  .gitRevert()
                  .revertMergeAndPush(
                      ArgumentMatchers.eq(Path.of("/repo/api")),
                      ArgumentMatchers.eq("ABC-1"),
                      ArgumentMatchers.eq("dev"),
                      ArgumentMatchers.eq("cafebabe1234"),
                      ArgumentMatchers.anyList()))
          .thenThrow(
              new RevertConflictException(
                  "cafebabe1234", "dev", "details", Path.of("/ABC-1-revert")))
          .thenReturn("0ddba11cafe0");
      Mockito.when(world.revertState().revertUnmerged(Path.of("/repo/api"), "ABC-1"))
          .thenReturn("");
      Outcome first = world.service().revert("a1");
      world
          .state()
          .updateTask("ABC-1", task -> task.withStatus(TaskStatus.DEPLOY_CONFLICT, "conflict", 2));

      Outcome outcome = world.service().revert("a1");

      Assertions.assertThat(first.kind()).isEqualTo(Outcome.Kind.CONFLICT);
      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Mockito.verify(world.gitRevert(), Mockito.times(1))
          .revertMergeAndPush(
              ArgumentMatchers.eq(Path.of("/repo/web")),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
      Assertions.assertThat(
              Objects.requireNonNull(world.state().task("ABC-1").orElseThrow().work().deployment())
                  .live())
          .isFalse();
    }
  }

  @Nested
  class ApiLandedAndWebNeverDid {

    @BeforeEach
    void onlyTheApiMergeWasRecorded() {
      world
          .state()
          .putTask(
              "ABC-1",
              TestDeployTaskBuilder.apiAndWebTask()
                  .withStatus(TaskStatus.DEPLOYED)
                  .withDeployment(
                      TestDeploymentBuilder.deployment()
                          .withTargets(
                              List.of(
                                  Deployment.Target.of("api", "dev").withMerge("cafebabe1234"),
                                  Deployment.Target.of("web", "dev")))
                          .build())
                  .build());
    }

    @Test
    void undoesTheRepositoryThatIsLiveWithoutEvenLookingUpOneThatNeverLanded() {
      Mockito.when(
              world
                  .gitRevert()
                  .revertMergeAndPush(
                      Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of()))
          .thenReturn("beef00991122");

      Outcome outcome = world.service().revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message())
          .contains("reverted api on dev (beef0099)", "REVERTED");
    }
  }
}
