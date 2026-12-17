package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.capability.deploy.TestDeployProjectsBuilder.deployProjects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.git.DeployState;
import dev.jagt.orchestrator.service.git.ForeignDeployWorktreeException;
import dev.jagt.orchestrator.service.git.GitDeploy;
import dev.jagt.orchestrator.service.git.MergeConflictException;
import dev.jagt.orchestrator.service.git.NothingToDeployException;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeClock;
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

class DeployServiceTest {

  @TempDir private Path root;
  private final ConfigService config = Mockito.mock(ConfigService.class);
  private final GitDeploy gitDeploy = Mockito.mock(GitDeploy.class);
  private final DeployState deployState = Mockito.mock(DeployState.class);
  private ConfigFile projects = deployProjects().build();
  private StateService state;
  private DeployService deploys;

  @BeforeEach
  void everyProjectDeploysOntoDev() {
    state = stateService().withRoot(root).build();
    Mockito.when(config.load()).thenAnswer(_ -> projects);
    Mockito.when(config.project(ArgumentMatchers.anyString()))
        .thenAnswer(call -> projects.projects().get(call.getArgument(0, String.class)));
    DeployTargets targets = new DeployTargets(config);
    deploys =
        new DeployService(
            state,
            targets,
            deployState,
            new DeployRunner(state, targets, gitDeploy, new FakeClock()));
  }

  @Test
  void refusesTaskThatIsNotThereNamingIt() {
    Assertions.assertThatThrownBy(() -> deploys.deploy("ABC-9"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("No task ABC-9")
        .extracting("code")
        .isEqualTo(Refusal.Code.NO_SUCH_TASK);
  }

  @Nested
  class OneProject {

    @BeforeEach
    void taskWaitsOnItsPipeline() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.projectTask()
              .withStatus(TaskStatus.CI_POLLING)
              .withMessage("MR: http://x")
              .build());
    }

    @Test
    void reportsFullDeployAsDoneAndStampsTheBranchItLandedOn() {
      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.stamp()).isEqualTo("deployed to dev");
    }

    @Test
    void blockedDeployWithNothingLandedNamesTheObstacleInsteadOfAdvisingTheSameRunAgain() {
      Mockito.when(
              gitDeploy.mergeIntoAndPush(
                  ArgumentMatchers.any(), ArgumentMatchers.eq("ABC-1"), ArgumentMatchers.eq("dev")))
          .thenThrow(
              new ForeignDeployWorktreeException(
                  Path.of("/repos/ABC-1-deploy"), Path.of("/repos/x")));

      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.message())
          .contains("/repos/ABC-1-deploy")
          .doesNotContain("Run `deploy ABC-1` again");
    }

    @Test
    void recordsTheMergeCommitTheDeployCreatedSoItCanBeReverted() {
      Mockito.when(
              gitDeploy.mergeIntoAndPush(
                  ArgumentMatchers.any(), ArgumentMatchers.eq("ABC-1"), ArgumentMatchers.eq("dev")))
          .thenReturn("cafebabe1234");

      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(
              Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
                  .targets()
                  .getFirst()
                  .landing()
                  .merge())
          .isEqualTo("cafebabe1234");
      Assertions.assertThat(outcome.message()).contains("cafebabe");
    }

    @Test
    void recordsTheLandingOnTheDeploymentBesideTheMergeCommitField() {
      Mockito.when(
              gitDeploy.mergeIntoAndPush(
                  ArgumentMatchers.any(), ArgumentMatchers.eq("ABC-1"), ArgumentMatchers.eq("dev")))
          .thenReturn("cafebabe1234");

      deploys.deploy("a1");

      Deployment deployment = state.task("ABC-1").orElseThrow().work().deployment();
      Assertions.assertThat(Objects.requireNonNull(deployment).at()).isEqualTo(1);
      Assertions.assertThat(deployment.targets().getFirst().landing().merge())
          .isEqualTo("cafebabe1234");
      Assertions.assertThat(deployment.targets().getFirst().deployBranch()).isEqualTo("dev");
    }

    @Test
    void handsBackConflictWithoutOpeningAnEditorOrTouchingTheTaskBranch() throws Exception {
      Path worktree = java.nio.file.Files.createDirectories(root.resolve("wt"));
      state.putTask(
          "ABC-2",
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.CI_POLLING)
              .standing(sb -> sb.message("MR: http://x"))
              .ticket(tb -> tb.alias("a2"))
              .build());
      Path deployWorktree = root.resolve("ABC-2-deploy");
      Mockito.doThrow(
              new MergeConflictException("ABC-2", "dev", "conflict in schema.yaml", deployWorktree))
          .when(gitDeploy)
          .mergeIntoAndPush(
              ArgumentMatchers.any(), ArgumentMatchers.eq("ABC-2"), ArgumentMatchers.eq("dev"));

      Outcome outcome = deploys.deploy("a2");

      Assertions.assertThat(worktree.resolve("task_context.md")).doesNotExist();
      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.CONFLICT);
      Assertions.assertThat(outcome.message())
          .contains(deployWorktree.toString())
          .contains("nothing pushed")
          .contains("deploy ABC-2")
          .doesNotContain("Live on the deploy branch");
      Assertions.assertThat(outcome.stamp()).isEqualTo("resolve conflict in " + deployWorktree);
    }

    @Test
    void refusesToLandTaskOntoTheVeryBranchItWasCutFrom() {
      Mockito.when(config.project("proj"))
          .thenReturn(new ProjectConfig("/repo", "origin/release", "release", List.of()));

      Assertions.assertThatThrownBy(() -> deploys.deploy("a1"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("base branch")
          .extracting("code")
          .isEqualTo(Refusal.Code.STATE);
      Mockito.verifyNoInteractions(gitDeploy, deployState);
    }

    @Test
    void refusesToGuessWhereToLandProjectThatNamesNoDeployBranch() {
      projects = deployProjects().withProjDeployBranch(null).build();

      Assertions.assertThatThrownBy(() -> deploys.deploy("ABC-1"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("deployBranch")
          .extracting("code")
          .isEqualTo(Refusal.Code.STATE);
    }
  }

  @Nested
  class OneProjectInConflict {

    @BeforeEach
    void theDeployWorktreeStandsAndTheFixIsPending() {
      Mockito.when(deployState.hasDeployWorktree(Path.of("/repo"), "ABC-1")).thenReturn(true);
    }

    @Test
    void recordsFixPushedAfterTheMergeAsTheTipAndKeepsTheMergeForRevert() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.projectTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withDeployment(
                  TestDeploymentBuilder.projectMergedAndConflictedBy(Deployment.Cause.MERGE)
                      .build())
              .build());
      Mockito.when(
              gitDeploy.mergeIntoAndPush(
                  ArgumentMatchers.any(), ArgumentMatchers.eq("ABC-1"), ArgumentMatchers.eq("dev")))
          .thenReturn("f1xf1x5678");
      Mockito.when(gitDeploy.isFix(ArgumentMatchers.any(), ArgumentMatchers.eq("f1xf1x5678")))
          .thenReturn(true);

      deploys.deploy("a1");

      Deployment.Target landed =
          Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
              .targets()
              .getFirst();
      Assertions.assertThat(landed.landing().merge()).isEqualTo("cafebabe1234");
      Assertions.assertThat(landed.tip()).isEqualTo("f1xf1x5678");
    }

    @Test
    void refusesPressWhileTheDeployWaitsOnTheSessionsFixAndLeavesTheStatusAlone() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.projectTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withMessage("red pipeline on the deploy commit: proj cafebabe")
              .withDeployment(
                  TestDeploymentBuilder.projectMergedAndConflictedBy(Deployment.Cause.RED_PIPELINE)
                      .build())
              .build());
      Mockito.when(deployState.deployResolved(Path.of("/repo"), "ABC-1", "dev")).thenReturn(false);
      Mockito.when(deployState.deployWorktreePath(Path.of("/repo"), "ABC-1"))
          .thenReturn(Path.of("/data/worktrees/proj/ABC-1-deploy"));

      Assertions.assertThatThrownBy(() -> deploys.deploy("a1"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("waits on the session's fix in /data/worktrees/proj/ABC-1-deploy");

      Assertions.assertThat(state.task("ABC-1").orElseThrow().standing().status())
          .isEqualTo(TaskStatus.DEPLOY_CONFLICT);
      Assertions.assertThat(state.task("ABC-1").orElseThrow().standing().message())
          .startsWith("red pipeline on the deploy commit");
      Mockito.verify(gitDeploy, Mockito.never())
          .mergeIntoAndPush(
              ArgumentMatchers.any(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
    }
  }

  @Nested
  class ApiAndWebApproved {

    @BeforeEach
    void bothRepositoriesLandOnDev() {
      state.putTask("ABC-1", TestDeployTaskBuilder.apiAndWebTask().build());
      Mockito.when(gitDeploy.mergeIntoAndPush(Path.of("/repo/api"), "ABC-1", "dev"))
          .thenReturn("cafebabe1234");
      Mockito.when(gitDeploy.mergeIntoAndPush(Path.of("/repo/web"), "ABC-1", "dev"))
          .thenReturn("f00dfeed5678");
    }

    @Test
    void landsEveryRepositoryTaskSpansInTheOrderItHoldsThem() {
      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message())
          .contains("api into dev (cafebabe)", "web into dev (f00dfeed)", "DEPLOYED");
      Assertions.assertThat(
              Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
                  .targets())
          .extracting(target -> target.landing().merge())
          .containsExactly("cafebabe1234", "f00dfeed5678");
    }

    @Test
    void namesWhatIsLiveAndWhatIsNotWhenRepositoryConflictsAfterAnotherHasLanded() {
      Path deployWorktree = root.resolve("ABC-1-deploy");
      Mockito.doThrow(
              new MergeConflictException("ABC-1", "dev", "conflict in Widget.java", deployWorktree))
          .when(gitDeploy)
          .mergeIntoAndPush(Path.of("/repo/web"), "ABC-1", "dev");

      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.CONFLICT);
      Assertions.assertThat(outcome.message())
          .contains(
              "CONFLICT merging web into dev",
              "Live on the deploy branch: api",
              "NOT deployed: web",
              deployWorktree.toString());
      Assertions.assertThat(outcome.stamp())
          .contains("Live on the deploy branch: api", "NOT deployed: web");
      Assertions.assertThat(
              Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
                  .targets())
          .extracting(target -> target.landing().merge())
          .containsExactly("cafebabe1234", null);
    }

    @Test
    void startsFromTheTopWhenDeployWorktreeIsLeftOverFromSomeRoundOtherThanConflict() {
      Mockito.when(deployState.hasDeployWorktree(Path.of("/repo/web"), "ABC-1")).thenReturn(true);

      deploys.deploy("a1");

      Mockito.verify(gitDeploy).mergeIntoAndPush(Path.of("/repo/api"), "ABC-1", "dev");
      Mockito.verify(gitDeploy).mergeIntoAndPush(Path.of("/repo/web"), "ABC-1", "dev");
    }

    @Test
    void landsTheRepositoriesThatHaveWorkAndPassesOverTheOnesWithNothingToDeploy() {
      Mockito.doThrow(new NothingToDeployException("ABC-1", "dev"))
          .when(gitDeploy)
          .mergeIntoAndPush(Path.of("/repo/api"), "ABC-1", "dev");

      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message())
          .contains("web into dev (f00dfeed)", "nothing to deploy in api", "DEPLOYED")
          .doesNotContain("api into dev");
    }

    @Test
    void refusesTheDeployWhenNoRepositoryHasAnythingToDeploy() {
      Mockito.doThrow(new NothingToDeployException("ABC-1", "dev"))
          .when(gitDeploy)
          .mergeIntoAndPush(
              ArgumentMatchers.any(), ArgumentMatchers.eq("ABC-1"), ArgumentMatchers.eq("dev"));

      Assertions.assertThatThrownBy(() -> deploys.deploy("a1"))
          .isInstanceOf(NothingToDeployException.class)
          .hasMessageContaining("Nothing to deploy");
      Assertions.assertThat(state.task("ABC-1").orElseThrow().standing().status())
          .isEqualTo(TaskStatus.APPROVED);
    }

    @Test
    void reportsAndRecordsWhatIsLiveWhenDeployBreaksOffForReasonNoWorktreeCanFix() {
      Mockito.doThrow(new PortFailure("Deploy push to dev was rejected"))
          .when(gitDeploy)
          .mergeIntoAndPush(Path.of("/repo/web"), "ABC-1", "dev");

      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
      Assertions.assertThat(outcome.message())
          .contains(
              "Live on the deploy branch: api",
              "NOT deployed: web",
              "Deploy push to dev was rejected");
      Assertions.assertThat(outcome.stamp())
          .contains("Live on the deploy branch: api", "NOT deployed: web");
      Assertions.assertThat(outcome.cause()).hasMessage("Deploy push to dev was rejected");
    }

    @Test
    void leavesNoDanglingWordWhenTheFailureItReportsCarriesNoMessage() {
      Mockito.doThrow(new PortFailure(""))
          .when(gitDeploy)
          .mergeIntoAndPush(Path.of("/repo/web"), "ABC-1", "dev");

      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
      Assertions.assertThat(outcome.message()).endsWith("NOT deployed: web.");
    }
  }

  @Nested
  class ApiAndWebWithoutDeployBranch {

    @BeforeEach
    void bothRepositoriesLandOnDevWhenTheyDeploy() {
      state.putTask("ABC-1", TestDeployTaskBuilder.apiAndWebTask().build());
      Mockito.doReturn("cafebabe1234")
          .when(gitDeploy)
          .mergeIntoAndPush(Path.of("/repo/api"), "ABC-1", "dev");
      Mockito.doReturn("f00dfeed5678")
          .when(gitDeploy)
          .mergeIntoAndPush(Path.of("/repo/web"), "ABC-1", "dev");
    }

    @Test
    void landsTheOtherRepositoryAndNamesTheOneSkippedWhenItHasNoDeployBranch() {
      projects = deployProjects().withWebDeployBranch(null).build();

      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message())
          .contains(
              "into dev (cafebabe)", "; DEPLOYED. Skipped, no deployBranch in jagt.yml: web.");
      Assertions.assertThat(
              Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
                  .targets())
          .extracting(Deployment.Target::project)
          .containsExactly("api");
      Mockito.verify(gitDeploy, Mockito.never())
          .mergeIntoAndPush(
              ArgumentMatchers.eq(Path.of("/repo/web")),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString());
    }

    @Test
    void refusesTheDeployWhenNoRepositoryHasDeployBranch() {
      projects = deployProjects().withApiDeployBranch(null).withWebDeployBranch(null).build();

      Assertions.assertThatThrownBy(() -> deploys.deploy("a1"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("deployBranch");
      Mockito.verifyNoInteractions(gitDeploy, deployState);
    }

    @Test
    void namesEveryRepositoryWhenNoneHasDeployBranch() {
      projects = deployProjects().withApiDeployBranch(null).withWebDeployBranch(null).build();

      Assertions.assertThatThrownBy(() -> deploys.deploy("a1"))
          .isInstanceOf(Refusal.class)
          .hasMessage(
              "No repository has a deployBranch in jagt.yml: api, web — set it to enable deploy");
    }

    @Test
    void refusesTheDeployWhenRepositoryDeploysIntoItsBaseBranchEvenWithAnotherSkipped() {
      projects = deployProjects().withWebDeployBranch(null).build();
      Mockito.when(config.project("api"))
          .thenReturn(new ProjectConfig("/repo/api", "origin/release", "release", List.of()));

      Assertions.assertThatThrownBy(() -> deploys.deploy("a1"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("base branch");
      Mockito.verifyNoInteractions(gitDeploy, deployState);
    }
  }

  @Nested
  class ApiAndWebInProgress {

    @Test
    void countsNothingAsLiveWhenTheFirstRepositoryOfFreshRoundConflicts() {
      state.putTask(
          "ABC-1", TestDeployTaskBuilder.apiAndWebTask().withStatus(TaskStatus.REVIEWED).build());
      state.updateTask(
          "ABC-1",
          t ->
              t.withWork(w ->
                  w.withDeployment(
                      TestDeploymentBuilder.deployment()
                          .withTargets(
                              List.of(
                                  Deployment.Target.of("api", "dev").withMerge("0ldc0mm1t111"),
                                  Deployment.Target.of("web", "dev").withMerge("0ldc0mm1t222")))
                          .build())));
      Mockito.doThrow(
              new MergeConflictException("ABC-1", "dev", "conflict", root.resolve("ABC-1-deploy")))
          .when(gitDeploy)
          .mergeIntoAndPush(Path.of("/repo/api"), "ABC-1", "dev");

      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.message())
          .contains("Live on the deploy branch: none", "NOT deployed: api, web");
    }

    @Test
    void repeatedDeployPicksUpAtTheRepositoryTheConflictLeftBehind() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.apiAndWebTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withDeployment(TestDeploymentBuilder.apiMergedAndWebConflicted().build())
              .build());
      Mockito.when(deployState.hasDeployWorktree(Path.of("/repo/web"), "ABC-1")).thenReturn(true);
      Mockito.when(gitDeploy.mergeIntoAndPush(Path.of("/repo/web"), "ABC-1", "dev"))
          .thenReturn("f00dfeed5678");

      Outcome outcome = deploys.deploy("a1");

      Mockito.verify(gitDeploy, Mockito.never())
          .mergeIntoAndPush(
              ArgumentMatchers.eq(Path.of("/repo/api")),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString());
      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message())
          .contains("web into dev (f00dfeed)", "already on the deploy branch: api (cafebabe)");
    }

    @Test
    void dropsTheParenthesisOfTheEarlierRepositoryWhenItsMergeIsUnknown() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.apiAndWebTask().withStatus(TaskStatus.DEPLOY_CONFLICT).build());
      state.updateTask(
          "ABC-1",
          t ->
              t.withWork(w ->
                  w.withDeployment(
                      TestDeploymentBuilder.deployment()
                          .withTargets(
                              List.of(
                                  Deployment.Target.of("api", "dev"),
                                  Deployment.Target.of("web", "dev")))
                          .build())));
      Mockito.when(gitDeploy.mergeIntoAndPush(Path.of("/repo/web"), "ABC-1", "dev"))
          .thenReturn("f00dfeed5678");

      Outcome outcome = deploys.deploy("a1");

      Assertions.assertThat(outcome.message())
          .contains("web into dev (f00dfeed)", "already on the deploy branch: api;")
          .doesNotContain("null");
    }

    @Test
    void pressAfterTheConflictedRepositoryLeftLandsTheUnpushedOnesWithoutOpeningAgain() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.apiAndWebTask().withStatus(TaskStatus.DEPLOY_CONFLICT).build());
      state.updateTask(
          "ABC-1",
          t ->
              t.withWork(w ->
                  w.withDeployment(
                      TestDeploymentBuilder.deployment()
                          .withTargets(
                              List.of(
                                  Deployment.Target.of("api", "dev").withMerge("cafebabe1234"),
                                  Deployment.Target.of("web", "dev")))
                          .build())));
      Mockito.when(gitDeploy.mergeIntoAndPush(Path.of("/repo/web"), "ABC-1", "dev"))
          .thenReturn("f00dfeed5678");

      Outcome outcome = deploys.deploy("a1");

      Mockito.verify(gitDeploy, Mockito.never())
          .mergeIntoAndPush(Path.of("/repo/api"), "ABC-1", "dev");
      Assertions.assertThat(outcome.message())
          .contains("web into dev (f00dfeed)", "already on the deploy branch: api (cafebabe)");
      Assertions.assertThat(
              Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
                  .targets()
                  .getFirst()
                  .landing()
                  .merge())
          .isEqualTo("cafebabe1234");
    }

    @Test
    void refusesPressWhenTheRecordedConflictsDeployWorktreeIsGoneInsteadOfMergingAgain() {
      state.putTask(
          "ABC-1",
          TestDeployTaskBuilder.apiAndWebTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withDeployment(TestDeploymentBuilder.apiMergedAndWebConflicted().build())
              .build());

      Mockito.when(deployState.deployWorktreePath(Path.of("/repo/web"), "ABC-1"))
          .thenReturn(Path.of("/data/worktrees/web/ABC-1-deploy"));

      Assertions.assertThatThrownBy(() -> deploys.deploy("a1"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("/data/worktrees/web/ABC-1-deploy");

      Mockito.verify(gitDeploy, Mockito.never())
          .mergeIntoAndPush(
              ArgumentMatchers.any(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
    }
  }
}
