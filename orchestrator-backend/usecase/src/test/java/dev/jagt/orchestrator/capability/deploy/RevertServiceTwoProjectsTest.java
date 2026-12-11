package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.capability.deploy.TestDeployProjectsBuilder.deployProjects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.git.DeployLeftovers;
import dev.jagt.orchestrator.service.git.GitRevert;
import dev.jagt.orchestrator.service.git.RevertConflictException;
import dev.jagt.orchestrator.service.git.RevertState;
import dev.jagt.orchestrator.task.TaskStatus;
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

class RevertServiceTwoProjectsTest {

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
  class ApiAndWebLanded {

    @BeforeEach
    void bothMergesWereRecorded() {
      state.putTask(
          "ABC-1", TestDeployTaskBuilder.apiAndWebTask().withStatus(TaskStatus.DEPLOYED).build());
      state.updateTask(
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
              gitRevert.revertMergeAndPush(
                  ArgumentMatchers.any(),
                  ArgumentMatchers.anyString(),
                  ArgumentMatchers.anyString(),
                  ArgumentMatchers.anyString(),
                  ArgumentMatchers.anyList()))
          .thenReturn("beef00991122");

      Outcome outcome = service.revert("a1");

      var undone = Mockito.inOrder(gitRevert, revertState);
      undone
          .verify(gitRevert)
          .revertMergeAndPush(Path.of("/repo/web"), "ABC-1", "dev", "f00dfeed5678", List.of());
      undone
          .verify(gitRevert)
          .revertMergeAndPush(Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of());
      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message())
          .contains("reverted web on dev", "api on dev", "REVERTED");
      Assertions.assertThat(
              Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
                  .targets())
          .extracting(target -> target.landing().merge())
          .containsOnlyNulls();
    }

    @Test
    void refusesTheUndoAsHalfDoneWhenOneRepositoryCouldNotBeReverted() {
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  Path.of("/repo/web"), "ABC-1", "dev", "f00dfeed5678", List.of()))
          .thenReturn("beef00991122");
      Mockito.doThrow(
              new IllegalStateException(
                  "the revert conflicts with work done there since the deploy"))
          .when(gitRevert)
          .revertMergeAndPush(Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of());

      Outcome outcome = service.revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
      Assertions.assertThat(outcome.message())
          .contains("reverted web on dev", "api still live on dev");
      Assertions.assertThat(outcome.stamp())
          .contains("reverted web on dev", "api still live on dev");
      Assertions.assertThat(
              Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
                  .targets())
          .extracting(target -> target.landing().merge())
          .containsExactly("cafebabe1234", null);
    }

    @Test
    void doesNotRevertAgainTheRepositoryThatWasRevertedBeforeAnotherConflicted() {
      state.updateTask(
          "ABC-1",
          t ->
              t.withWork(
                  w -> w.withDeployment(Objects.requireNonNull(t.work().deployment()).withAt(2))));
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  ArgumentMatchers.eq(Path.of("/repo/web")),
                  ArgumentMatchers.eq("ABC-1"),
                  ArgumentMatchers.eq("dev"),
                  ArgumentMatchers.eq("f00dfeed5678"),
                  ArgumentMatchers.anyList()))
          .thenReturn("beef00991122");
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  ArgumentMatchers.eq(Path.of("/repo/api")),
                  ArgumentMatchers.eq("ABC-1"),
                  ArgumentMatchers.eq("dev"),
                  ArgumentMatchers.eq("cafebabe1234"),
                  ArgumentMatchers.anyList()))
          .thenThrow(
              new RevertConflictException(
                  "cafebabe1234", "dev", "details", Path.of("/ABC-1-revert")))
          .thenReturn("0ddba11cafe0");
      Mockito.when(revertState.revertUnmerged(Path.of("/repo/api"), "ABC-1")).thenReturn("");
      Outcome first = service.revert("a1");
      state.updateTask("ABC-1", task -> task.withStatus(TaskStatus.DEPLOY_CONFLICT, "conflict", 2));

      Outcome outcome = service.revert("a1");

      Assertions.assertThat(first.kind()).isEqualTo(Outcome.Kind.CONFLICT);
      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Mockito.verify(gitRevert, Mockito.times(1))
          .revertMergeAndPush(
              ArgumentMatchers.eq(Path.of("/repo/web")),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
      Assertions.assertThat(
              Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment()).live())
          .isFalse();
    }
  }

  @Nested
  class ApiLandedAndWebNeverDid {

    @BeforeEach
    void onlyTheApiMergeWasRecorded() {
      state.putTask(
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
              gitRevert.revertMergeAndPush(
                  Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of()))
          .thenReturn("beef00991122");

      Outcome outcome = service.revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message())
          .contains("reverted api on dev (beef0099)", "REVERTED");
    }
  }
}
