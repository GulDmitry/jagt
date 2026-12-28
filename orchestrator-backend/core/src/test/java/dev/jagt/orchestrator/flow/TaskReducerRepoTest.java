package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.deploy.DeployPhase;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class TaskReducerRepoTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});
  private static final DeployMoves DEPLOYS = REDUCER.deploys();
  private static final HostMoves HOSTS = REDUCER.hosts();
  private static final RepoMoves REPOS = REDUCER.repos();

  private final TaskState openedThree =
      DEPLOYS.deployStepped(
          TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
              .repos(
                  List.of(
                      new TaskRepo("alpha", "/alpha-wt", "git@host:g/alpha.git", "http://mr/alpha"),
                      new TaskRepo("beta", "/beta-wt", "git@host:g/beta.git", "http://mr/beta"),
                      new TaskRepo(
                          "gamma", "/gamma-wt", "git@host:g/gamma.git", "http://mr/gamma")))
              .build(),
          new DeployStep.Opened(
              List.of(
                  Deployment.Target.of("alpha", "dev"),
                  Deployment.Target.of("beta", "dev"),
                  Deployment.Target.of("gamma", "dev"))),
          1_000);

  private final TaskState openedTwo =
      DEPLOYS.deployStepped(
          TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
              .repos(
                  List.of(
                      new TaskRepo("alpha", "/alpha-wt", "git@host:g/alpha.git", "http://mr/alpha"),
                      new TaskRepo("beta", "/beta-wt", "git@host:g/beta.git", "http://mr/beta")))
              .build(),
          new DeployStep.Opened(
              List.of(Deployment.Target.of("alpha", "dev"), Deployment.Target.of("beta", "dev"))),
          1_000);

  @Nested
  class Attach {

    @Test
    void secondGitChangeFoundReplacesTheOneParked() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .gate(gb -> gb.gitTrust(GitTrust.of(Map.of("a", "1"))))
              .build();
      TaskState first = REPOS.gitChanged(task, "a changed");

      TaskState second = REPOS.gitChanged(first, "a changed; b added");

      assertThat(Objects.requireNonNull(second.gate().gitTrust()).changed())
          .isEqualTo("a changed; b added");
    }

    @Test
    void repositoryAttachedEndsTheRequestForOne() {
      TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
      TaskState asked = REPOS.repoAsked(task, "registry");

      TaskState attached = REPOS.repoAttached(asked, TaskRepo.of("registry", "/wt-registry"));

      assertThat(attached.work().asksForRepository()).isFalse();
      assertThat(attached.repos()).extracting(TaskRepo::project).contains("registry");
    }

    @Test
    void repositoryRequestEndsWhereTheReportNamesNone() {
      TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
      TaskState asked = REPOS.repoAsked(task, "registry");

      TaskState unasked = REPOS.repoAsked(asked, null);

      assertThat(asked.work().asksForRepository()).isTrue();
      assertThat(unasked.work().asksForRepository()).isFalse();
    }

    @Test
    void placesTaskInTheRepositoriesItsPlanNamedInPlaceOfItsScratchFolder() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
              .repos(List.of(TaskRepo.of(null, "/scratch/ABC-9")))
              .ticket(tb -> tb.baseBranch("origin/feature/parent"))
              .build();

      TaskState placed =
          REPOS.placed(
              task,
              List.of(TaskRepo.of("api", "/wt-api"), TaskRepo.of("web", "/wt-web")),
              "feature/parent");

      assertThat(placed.placement().projects()).containsExactly("api", "web");
      assertThat(placed.standing().status()).isEqualTo(TaskStatus.PLAN_PENDING);
      assertThat(placed.ticket().baseBranch()).isEqualTo("feature/parent");
    }

    @Test
    void placesTaskThatAskedForRepositoryWithoutKeepingTheRequest() {
      TaskState task =
          REPOS.repoAsked(
              TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
                  .repos(List.of(TaskRepo.of(null, "/scratch/ABC-9")))
                  .build(),
              "registry");

      TaskState placed = REPOS.placed(task, List.of(TaskRepo.of("api", "/wt-api")), null);

      assertThat(placed.work().asksForRepository()).isFalse();
      assertThat(placed.ticket().baseBranch()).isNull();
    }

    @Test
    void reportNeedingNoRepositoryEndsTheRequestForOne() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.repoRequest("registry"))
              .build();

      TaskState reported = REPOS.repoAsked(task, null);

      assertThat(reported.work().asksForRepository()).isFalse();
    }
  }

  @Nested
  class Reads {

    @Test
    void newHeadMakesTheChecksReadOnTheOldOneStale() {
      TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING).build();
      TaskState read =
          HOSTS.checksRead(
              HOSTS.headSeen(task, new PushedTips("a1")),
              Pipeline.RED,
              new PushedTips("a1"),
              List.of());

      TaskState moved = HOSTS.headSeen(read, new PushedTips("a2"));

      assertThat(read.checks().read()).isEqualTo("failed");
      assertThat(moved.checks().read()).isNull();
    }

    @Test
    void anApprovalReadIsKeptAsTheHostSaidIt() {
      TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEWED).build();

      TaskState approved = HOSTS.approvalRead(task, true);

      assertThat(approved.round().approved()).isTrue();
    }

    @Test
    void disarmsTheInfraRetryArmedForTheCommitBeforeWhenTheHeadMoves() {
      InfraRetry armed =
          InfraRetry.armed(
              9_000,
              "shop",
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure",
              1,
              3);
      TaskState read =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.toBuilder().headTip("aaa").infraRetries(List.of(armed)).build());

      TaskState moved = HOSTS.headSeen(read, new PushedTips("bbb"));

      assertThat(read.checks().infraRetries()).containsExactly(armed);
      assertThat(moved.checks().infraRetries()).isEmpty();
    }

    @Test
    void keepsTheInfraRetryArmedWhenTheSameHeadIsSeenAgain() {
      InfraRetry armed =
          InfraRetry.armed(
              9_000,
              "shop",
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure",
              1,
              3);
      TaskState read =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.toBuilder().headTip("aaa").infraRetries(List.of(armed)).build());

      TaskState again = HOSTS.headSeen(read, new PushedTips("aaa"));

      assertThat(again.checks().infraRetries()).containsExactly(armed);
    }

    @Test
    void forgetsWhatWasReadAboutRequestWhenTheTaskIsPointedAtAnotherOne() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/1")))
              .round(rb -> rb.approved(true).requestOpenedAt(1_700_000_000_000L))
              .build()
              .withChecks(c -> c.toBuilder().pipelineStatus("success").build());

      TaskState relinked =
          HOSTS.requestLinked(task, Map.of(), "https://host/mr/2", false, 1_700_000_005_000L);

      assertThat(relinked.round().approved()).isNull();
      assertThat(relinked.checks().pipelineStatus()).isNull();
      assertThat(relinked.round().requestOpenedAt()).isEqualTo(1_700_000_005_000L);
    }

    @Test
    void forgetsTheInfraRetriesOfRoundWhenNewRoundIsShipped() {
      TaskState polling =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/9")))
              .build()
              .withChecks(c ->
                  c.withInfraRetries(
                      List.of(
                          InfraRetry.armed(
                              5_000,
                              "shop",
                              "https://host/p/1",
                              "unit-tests",
                              "runner_system_failure",
                              1,
                              3))));

      TaskState round = HOSTS.requestLinked(polling, Map.of(), "https://host/mr/9", true, 2_000L);

      assertThat(round.checks().infraRetries()).isEmpty();
    }

    @Test
    void readsTheRequestsMergedOnceTheOnlyOpenOneLeavesTheTask() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
              .repos(
                  List.of(
                      new TaskRepo("api", "/wt", "git@host:g/api.git", "http://mr/api"),
                      new TaskRepo("web", "/web-wt", "git@host:g/web.git", "http://mr/web")))
              .build()
              .withRepos(r -> r.withMergedByHost("api"));

      TaskState left = REPOS.repoLeft(task, "web", 2_000);

      assertThat(left.placement().projects()).containsExactly("api");
      assertThat(left.placement().requestsMerged()).isTrue();
    }
  }

  @Nested
  class Leaves {

    @Test
    void keepsTheOnlyRepositoryOfTaskWhoseRequestWasClosed() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
              .repos(List.of(new TaskRepo("api", "/wt", "git@host:g/api.git", "http://mr/api")))
              .build();

      TaskState left = REPOS.repoLeft(task, "api", 2_000);

      assertThat(left.placement().projects()).containsExactly("api");
    }

    @Test
    void keepsTheLandedTargetInTheRecordWhereItsRepositoryLeavesTheTask() {
      TaskState merged =
          DEPLOYS.deployStepped(
              DEPLOYS.deployStepped(
                  DEPLOYS.deployStepped(openedThree, new DeployStep.Merged("alpha", "a1"), 1_100),
                  new DeployStep.Merged("beta", "b1"),
                  1_100),
              new DeployStep.Merged("gamma", "c1"),
              1_100);
      TaskState red =
          DEPLOYS.deployStepped(
              merged, new DeployStep.Conflicted("beta", Deployment.Cause.RED_PIPELINE), 1_200);

      TaskState left = REPOS.repoLeft(red, "beta", 2_000);

      assertThat(left.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
      assertThat(left.placement().projects()).containsExactly("alpha", "gamma");
      assertThat(Objects.requireNonNull(left.work().deployment()).targets())
          .extracting(Deployment.Target::project)
          .containsExactly("alpha", "beta", "gamma");
      assertThat(left.work().deployment().tips()).contains("beta@b1");
      assertThat(left.work().deployment().targets()).noneMatch(Deployment.Target::conflicted);
    }

    @Test
    void leavesTheDeployLandingSoItsCheckIsAskedAgainWhereTheConflictedRepositoryLeavesTheTask() {
      TaskState merged =
          DEPLOYS.deployStepped(
              DEPLOYS.deployStepped(openedTwo, new DeployStep.Merged("alpha", "a1"), 1_100),
              new DeployStep.Merged("beta", "b1"),
              1_100);
      TaskState red =
          DEPLOYS.deployStepped(
              merged, new DeployStep.Conflicted("beta", Deployment.Cause.RED_PIPELINE), 1_200);

      TaskState left = REPOS.repoLeft(red, "beta", 2_000);
      TaskState asked = DEPLOYS.deployStepped(left, new DeployStep.Asked("dg"), 1_300);

      assertThat(DeployPhase.of(left.work().deployment())).isEqualTo(DeployPhase.LANDING);
      assertThat(DeployPhase.of(asked.work().deployment())).isEqualTo(DeployPhase.CHECK_ASKED);
    }

    @Test
    void keepsTheDeployConflictWhereTheConflictedRepositoryIsTheTasksOnlyOne() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
              .repos(
                  List.of(
                      new TaskRepo(
                          "alpha", "/alpha-wt", "git@host:g/alpha.git", "http://mr/alpha")))
              .build();
      TaskState opened =
          DEPLOYS.deployStepped(
              task, new DeployStep.Opened(List.of(Deployment.Target.of("alpha", "dev"))), 1_000);
      TaskState red =
          DEPLOYS.deployStepped(
              opened, new DeployStep.Conflicted("alpha", Deployment.Cause.RED_PIPELINE), 1_100);

      TaskState left = REPOS.repoLeft(red, "alpha", 2_000);

      assertThat(left.standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
      assertThat(Objects.requireNonNull(left.work().deployment()).conflictedTarget()).isPresent();
    }

    @Test
    void offersDeployAgainWhereTheConflictedRepositoryLeavesAndNothingLanded() {
      TaskState conflicted =
          DEPLOYS.deployStepped(
              openedTwo, new DeployStep.Conflicted("beta", Deployment.Cause.MERGE), 1_100);

      TaskState left = REPOS.repoLeft(conflicted, "beta", 2_000);

      assertThat(left.standing().status()).isEqualTo(TaskStatus.REVIEWED);
      assertThat(Objects.requireNonNull(left.work().deployment()).conflictedTarget()).isEmpty();
    }

    @Test
    void holdsTheDeployConflictOnTheUnpushedRepositoryWhereTheMergeConflictedOneLeavesTheTask() {
      TaskState merged =
          DEPLOYS.deployStepped(openedThree, new DeployStep.Merged("alpha", "a1"), 1_100);
      TaskState conflicted =
          DEPLOYS.deployStepped(
              merged, new DeployStep.Conflicted("beta", Deployment.Cause.MERGE), 1_200);

      TaskState left = REPOS.repoLeft(conflicted, "beta", 2_000);

      assertThat(left.standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
      assertThat(left.placement().projects()).containsExactly("alpha", "gamma");
      assertThat(Objects.requireNonNull(left.work().deployment()).targets())
          .extracting(Deployment.Target::project)
          .containsExactly("alpha", "gamma");
      assertThat(left.work().deployment().at()).isEqualTo(1);
      assertThat(left.work().deployment().conflictedTarget()).isEmpty();
      assertThat(left.work().deployment().targets().getFirst().landing().merge()).isEqualTo("a1");
      assertThat(DeployPhase.of(left.work().deployment())).isEqualTo(DeployPhase.LANDING);
    }
  }

  @Nested
  class ConflictedLeaves {

    @Test
    void landsDeployedWhereTheMergeConflictedLastRepositoryLeavesAfterAnotherLanded() {
      TaskState merged =
          DEPLOYS.deployStepped(openedTwo, new DeployStep.Merged("alpha", "a1"), 1_100);
      TaskState conflicted =
          DEPLOYS.deployStepped(
              merged, new DeployStep.Conflicted("beta", Deployment.Cause.MERGE), 1_200);

      TaskState left = REPOS.repoLeft(conflicted, "beta", 2_000);

      assertThat(left.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
      assertThat(Objects.requireNonNull(left.work().deployment()).targets())
          .extracting(Deployment.Target::project)
          .containsExactly("alpha");
      assertThat(left.work().deployment().conflictedTarget()).isEmpty();
    }

    @Test
    void stampsTheDepartureTimeWhereTheConflictedLastRepositoryLeavesAndDeployedLands() {
      TaskState alpha =
          DEPLOYS.deployStepped(openedThree, new DeployStep.Merged("alpha", "a1"), 1_100);
      TaskState beta = DEPLOYS.deployStepped(alpha, new DeployStep.Merged("beta", "b1"), 1_150);
      TaskState conflicted =
          DEPLOYS.deployStepped(
              beta, new DeployStep.Conflicted("gamma", Deployment.Cause.MERGE), 1_200);

      TaskState left = REPOS.repoLeft(conflicted, "gamma", 2_000);

      assertThat(left.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
      assertThat(left.standing().lastActiveAt()).isEqualTo(2_000);
      assertThat(left.standing().history().getLast().at()).isEqualTo(2_000);
    }

    @Test
    void stampsTheDepartureTimeWhereTheConflictedRepositoryLeavesAndReviewedLands() {
      TaskState conflicted =
          DEPLOYS.deployStepped(
              openedTwo, new DeployStep.Conflicted("beta", Deployment.Cause.MERGE), 1_100);

      TaskState left = REPOS.repoLeft(conflicted, "beta", 2_000);

      assertThat(left.standing().status()).isEqualTo(TaskStatus.REVIEWED);
      assertThat(left.standing().lastActiveAt()).isEqualTo(2_000);
      assertThat(left.standing().history().getLast().at()).isEqualTo(2_000);
    }

    @Test
    void leavesNothingToPushWhereThePipelineConflictedRepositoryLeavesTheTask() {
      TaskState red =
          DEPLOYS.deployStepped(
              openedThree, new DeployStep.Conflicted("beta", Deployment.Cause.RED_PIPELINE), 1_200);

      TaskState left = REPOS.repoLeft(red, "beta", 2_000);

      assertThat(Objects.requireNonNull(left.work().deployment()).at()).isEqualTo(2);
    }

    @Test
    void requestHolderBecomesPrimaryWhereThePrimaryHoldsNoRequest() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
              .repos(
                  List.of(
                      new TaskRepo("alpha", "/alpha-wt", "git@host:g/alpha.git", null),
                      new TaskRepo("beta", "/beta-wt", "git@host:g/beta.git", "http://mr/beta")))
              .build();

      TaskState moved = REPOS.requestHolderFirst(task);

      assertThat(moved.project()).isEqualTo("beta");
      assertThat(moved.placement().projects()).containsExactly("beta", "alpha");
    }

    @Test
    void keepsTheDeployConflictWhereAnotherRepositoryThanTheConflictedOneLeavesTheTask() {
      TaskState red =
          DEPLOYS.deployStepped(
              openedThree, new DeployStep.Conflicted("beta", Deployment.Cause.RED_PIPELINE), 1_200);

      TaskState left = REPOS.repoLeft(red, "gamma", 2_000);

      assertThat(left.standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
      assertThat(
              Objects.requireNonNull(left.work().deployment())
                  .conflictedTarget()
                  .orElseThrow()
                  .project())
          .isEqualTo("beta");
    }
  }
}
