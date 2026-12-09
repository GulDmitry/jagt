package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.capability.deploy.TestDeployProjectsBuilder.deployProjects;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.git.DeployLeftovers;
import dev.jagt.orchestrator.service.git.GitRevert;
import dev.jagt.orchestrator.service.git.RevertConflictException;
import dev.jagt.orchestrator.service.git.RevertState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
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

class RevertServiceTest {

  @TempDir private Path root;
  private final ConfigService config = Mockito.mock(ConfigService.class);
  private final DeployLeftovers deployLeftovers = Mockito.mock(DeployLeftovers.class);
  private final GitRevert gitRevert = Mockito.mock(GitRevert.class);
  private final RevertState revertState = Mockito.mock(RevertState.class);
  private ConfigFile projects = deployProjects().build();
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

  @Test
  void refusesTaskThatIsNotThereNamingIt() {
    Assertions.assertThatThrownBy(() -> service.revert("ABC-9"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("No task ABC-9")
        .extracting("code")
        .isEqualTo(Refusal.Code.NO_SUCH_TASK);
  }

  @Test
  void revertsTheFixesOfDeployWithItsMergeNewestFirst() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .ticket(tb -> tb.alias("a1"))
            .work(wb ->
                wb.deployment(
                    TestDeploymentBuilder.deployment()
                        .withTargets(
                            List.of(
                                Deployment.Target.of("proj", "dev")
                                    .withMerge("cafebabe1234")
                                    .withFix("f1x1")
                                    .withFix("f1x2")))
                        .build()))
            .build());
    Mockito.when(
            gitRevert.revertMergeAndPush(
                ArgumentMatchers.any(),
                ArgumentMatchers.eq("ABC-1"),
                ArgumentMatchers.eq("dev"),
                ArgumentMatchers.eq("cafebabe1234"),
                ArgumentMatchers.eq(List.of("f1x2", "f1x1"))))
        .thenReturn("f00dfeed5678");

    Outcome outcome = service.revert("a1");

    Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
    Assertions.assertThat(
            Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment()).live())
        .isFalse();
    Mockito.verify(gitRevert)
        .revertMergeAndPush(
            ArgumentMatchers.any(),
            ArgumentMatchers.eq("ABC-1"),
            ArgumentMatchers.eq("dev"),
            ArgumentMatchers.eq("cafebabe1234"),
            ArgumentMatchers.eq(List.of("f1x2", "f1x1")));
  }

  @Test
  void listsEveryRepositoryEvenOneWhoseProjectLeftTheConfiguration() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of(null, null, TaskStatus.DEPLOYED)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("gone", "/gone-wt")))
            .ticket(tb -> tb.alias("a1"))
            .build());

    Assertions.assertThatThrownBy(() -> service.revert("a1"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("api: on dev no merge names the task")
        .hasMessageContaining("gone: no deploy branch is configured");
  }

  @Test
  void revertsWhatLandedWhenRepositoryThatNeverLandedHasLeftTheConfiguration() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("gone", "/gone-wt")))
            .ticket(tb -> tb.alias("a1"))
            .build());
    state.updateTask(
        "ABC-1",
        t ->
            t.withWork(w ->
                w.withDeployment(
                    TestDeploymentBuilder.deployment()
                        .withTargets(
                            List.of(
                                Deployment.Target.of("api", "dev").withMerge("cafebabe1234"),
                                Deployment.Target.of("gone", "dev")))
                        .build())));
    Mockito.when(config.project("gone"))
        .thenThrow(new IllegalArgumentException("Unknown project 'gone'"));
    Mockito.when(
            gitRevert.revertMergeAndPush(
                Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of()))
        .thenReturn("beef00991122");

    Outcome outcome = service.revert("a1");

    Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
  }

  @Nested
  class OneProjectLanded {

    @BeforeEach
    void theMergeWasRecorded() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
              .ticket(tb -> tb.alias("a1"))
              .work(wb ->
                  wb.deployment(
                      TestDeploymentBuilder.deployment()
                          .withTargets(
                              List.of(
                                  Deployment.Target.of("proj", "dev").withMerge("cafebabe1234")))
                          .build()))
              .build());
    }

    @Test
    void revertsTheDeployedMergeAndReportsTheUndoAsDone() {
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  ArgumentMatchers.any(),
                  ArgumentMatchers.eq("ABC-1"),
                  ArgumentMatchers.eq("dev"),
                  ArgumentMatchers.eq("cafebabe1234"),
                  ArgumentMatchers.anyList()))
          .thenReturn("f00dfeed5678");

      Outcome outcome = service.revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message()).contains("f00dfeed");
      Assertions.assertThat(outcome.stamp()).isEqualTo("reverted on dev (f00dfeed)");
    }

    @Test
    void revertsOnTheBranchTheMergeLandedOnWhenTheConfigurationMovedSince() {
      projects = deployProjects().withProjDeployBranch("staging").build();
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  ArgumentMatchers.any(),
                  ArgumentMatchers.eq("ABC-1"),
                  ArgumentMatchers.eq("dev"),
                  ArgumentMatchers.eq("cafebabe1234"),
                  ArgumentMatchers.anyList()))
          .thenReturn("f00dfeed5678");

      service.revert("a1");

      Mockito.verify(gitRevert)
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.eq("ABC-1"),
              ArgumentMatchers.eq("dev"),
              ArgumentMatchers.eq("cafebabe1234"),
              ArgumentMatchers.anyList());
      Mockito.verify(gitRevert, Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.eq("staging"),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
    }

    @Test
    void refusesToUndoDeployOntoBranchThatIsTheBaseBranch() {
      projects = deployProjects().withProjDeployBranch("main").build();

      Assertions.assertThatThrownBy(() -> service.revert("a1"))
          .hasMessageContaining("deployBranch equals the base branch");
      Mockito.verify(gitRevert, Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
    }

    @Test
    void handsConflictingRevertBackAsConflictNamingItsWorktreeAndPushesNothing() {
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  ArgumentMatchers.any(),
                  ArgumentMatchers.eq("ABC-1"),
                  ArgumentMatchers.eq("dev"),
                  ArgumentMatchers.eq("cafebabe1234"),
                  ArgumentMatchers.anyList()))
          .thenThrow(
              new RevertConflictException(
                  "cafebabe1234", "dev", "details", Path.of("/ABC-1-revert")));

      Outcome outcome = service.revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.CONFLICT);
      Assertions.assertThat(outcome.message()).contains("/ABC-1-revert", "dev");
      Deployment.Target stopped =
          Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
              .conflictedTarget()
              .orElseThrow();
      Assertions.assertThat(Objects.requireNonNull(stopped.progress().conflict()).cause())
          .isEqualTo(Deployment.Cause.REVERT);
      Assertions.assertThat(stopped.landed()).isTrue();
    }
  }

  @Nested
  class OneProjectWithoutRecordedMerge {

    @BeforeEach
    void theDeployRecordedNoMerge() {
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.DEPLOYED).build());
    }

    @Test
    void refusesToGuessTheMergeCommitOfDeployItDidNotRecord() {
      Assertions.assertThatThrownBy(() -> service.revert("a1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("`revert ABC-1 <sha>` takes the one you pick out")
          .hasMessageContaining("proj: on dev no merge names the task")
          .hasMessageNotContaining("by hand");
      Mockito.verify(gitRevert, Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
      Assertions.assertThat(state.task("ABC-1").orElseThrow().standing().status())
          .isEqualTo(TaskStatus.DEPLOYED);
    }

    @Test
    void listsTheCandidateMergesNewestFirstWhenNoMergeWasRecorded() {
      Mockito.when(facts.mergeCandidates(Path.of("/repo"), "dev", "ABC-1"))
          .thenReturn(
              List.of(
                  new GitCaseFacts.Candidate("bbbbbbbb2222", "2026-11-02", "Merge ABC-1 again"),
                  new GitCaseFacts.Candidate("aaaaaaaa1111", "2026-11-01", "Merge ABC-1")));

      Assertions.assertThatThrownBy(() -> service.revert("a1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining(
              "bbbbbbbb 2026-11-02 Merge ABC-1 again; aaaaaaaa 2026-11-01 Merge ABC-1");
    }

    @Test
    void revertsThePickedMergeWithItsFullShaWhenNoMergeWasRecorded() {
      Mockito.when(facts.mergeCandidates(Path.of("/repo"), "dev", "ABC-1"))
          .thenReturn(List.of(listed));

      Outcome outcome = service.revertPicked("a1", "aaaaaaa");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
    }

    @Test
    void refusesPickThatIsNoneOfTheCandidates() {
      Assertions.assertThatThrownBy(() -> service.revertPicked("a1", "deadbeef"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("`deadbeef` is none of the candidates");
      Mockito.verify(gitRevert, Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
    }
  }

  @Nested
  class ApiAndWebWithoutRecordedMerge {

    @BeforeEach
    void webDeploysOntoStaging() {
      state.putTask(
          "ABC-1", TestDeployTaskBuilder.apiAndWebTask().withStatus(TaskStatus.DEPLOYED).build());
      projects = deployProjects().withWebDeployBranch("staging").build();
    }

    @Test
    void leavesTheOtherRepositoryLiveWhenThePickedMergeIsOneOfSeveral() {
      Mockito.when(facts.mergeCandidates(Path.of("/repo/api"), "dev", "ABC-1"))
          .thenReturn(List.of(listed));

      Outcome outcome = service.revertPicked("a1", "aaaaaaa");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
      Assertions.assertThat(outcome.message()).contains("api").contains("still live");
    }

    @Test
    void listsCandidatesOfEveryRepositoryWhenNoMergeCommitWasEverRecorded() {
      Assertions.assertThatThrownBy(() -> service.revert("a1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("api: on dev no merge names the task")
          .hasMessageContaining("web: on staging no merge names the task");
    }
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
