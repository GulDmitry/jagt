package dev.jagt.orchestrator.service.worktree.change;

import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.TestProjectConfigBuilder;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.StackedBase;
import dev.jagt.orchestrator.service.git.TreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class WorktreeChangesTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final TreeChanges treeChanges = mock(TreeChanges.class);
  private final BranchPosition branchPosition = mock(BranchPosition.class);
  private final StackedBase stackedBase = mock(StackedBase.class);

  @Nested
  class UncommittedAndHeldWork {
    @Test
    void holdsWorkWhereItsOnlyChangeIsNewFileNotYetCommitted() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(true);

      boolean holdsWork =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .holdsWork("demo", "/wt", "main");

      assertThat(holdsWork).isTrue();
    }

    @Test
    void namesTheUnrecordedBaseBranchTheWorktreeStandsOn() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(stackedBase.unrecordedBase(Path.of("/repo"), Path.of("/wt"), "main", "ABC-42"))
          .thenReturn(Optional.of("ABC-41"));

      Optional<String> base =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .unrecordedBase("demo", "/wt", "main", "ABC-42");

      assertThat(base).contains("ABC-41");
    }

    @Test
    void namesNoBaseWhereGitCannotAnswerSoIgnoranceNeverRefusesTheShip() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(stackedBase.unrecordedBase(any(Path.class), any(Path.class), any(), any()))
          .thenThrow(new Processes.CommandFailed("git for-each-ref failed"));

      Optional<String> base =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .unrecordedBase("demo", "/wt", "main", "ABC-42");

      assertThat(base).isEmpty();
    }

    @Test
    void keepsRepositoryGitCannotAnswerForAsHoldingWorkSoNoneIsLeftOnIgnorance() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(any(Path.class), any(Path.class)))
          .thenThrow(
              new Processes.CommandFailed(
                  "git status in /wt failed (exit 128): not a git repository"));

      boolean holdsWork =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .holdsWork("demo", "/wt", "main");

      assertThat(holdsWork).isTrue();
    }

    @Test
    void findsUncommittedChangesWhereAnyRepositoryHoldsThem() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(configService.project("web"))
          .thenReturn(new ProjectConfig("/web", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(false);
      when(treeChanges.hasUncommittedChanges(Path.of("/web"), Path.of("/wt-web"))).thenReturn(true);
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("web", "/wt-web")))
              .build();

      WorktreeChanges changes =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase);

      assertThat(changes.uncommitted(task)).contains(true);
      assertThat(changes.anyUncommitted(task)).isTrue();
    }

    @Test
    void findsNoUncommittedChangesWhereEveryRepositoryIsClean() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(false);
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .uncommitted(task))
          .contains(false);
    }

    @Test
    void holdsNoWorkWhereTheWorktreeIsCleanAndNothingIsAheadOfItsTarget() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .holdsWork("demo", "/wt", "main"))
          .isFalse();
    }

    @Test
    void holdsWorkWhereCommitsAreAheadOfTheTargetThoughTheWorktreeIsClean() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(branchPosition.aheadOfTarget(Path.of("/repo"), Path.of("/wt"), "main")).thenReturn(true);

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .holdsWork("demo", "/wt", "main"))
          .isTrue();
    }
  }

  @Nested
  class Snapshots {
    @Test
    void readsEveryQuestionOnceForOneRepository() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(true);
      when(branchPosition.aheadOfTarget(Path.of("/repo"), Path.of("/wt"), "main")).thenReturn(true);

      RepoChange change =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .snapshot("demo", "/wt", "main");

      assertThat(change)
          .isEqualTo(repoChange("demo").withUntracked(true).withAheadOfTarget(true).build());
    }

    @Test
    void readsTrackedChangeApartFromAnUntrackedFile() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasTrackedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(true);
      when(treeChanges.hasUncommittedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(true);

      RepoChange change =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .snapshot("demo", "/wt", "main");

      assertThat(change).isEqualTo(repoChange("demo").withTrackedChanged(true).build());
    }

    @Test
    void isUnreadableWhereGitFailsForTheRepository() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasTrackedChanges(any(Path.class), any(Path.class)))
          .thenThrow(new Processes.CommandFailed("git status in /wt failed (exit 128)"));

      RepoChange change =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .snapshot("demo", "/wt", "main");

      assertThat(change).isEqualTo(repoChange("demo").unreadable());
    }

    @Test
    void readsEachPlacedRepositoryOfTheTaskByProjectAndSkipsOneStillInItsScratchFolder() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(configService.project("web"))
          .thenReturn(new ProjectConfig("/web", "origin/main", "dev", List.of()));
      when(branchPosition.unpublished(Path.of("/web"), Path.of("/wt-web"))).thenReturn(true);
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(
                  List.of(
                      TaskRepo.of("demo", "/wt"),
                      TaskRepo.of("web", "/wt-web"),
                      TaskRepo.of(null, "/scratch")))
              .build();

      Map<String, RepoChange> changes =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .snapshot(task);

      assertThat(changes)
          .containsOnlyKeys("demo", "web")
          .containsEntry("demo", repoChange("demo").build())
          .containsEntry("web", repoChange("web").withUnpublished(true).build());
    }
  }

  @Nested
  class TreeStateReads {
    @Test
    void readsWorktreeGitCannotAnswerForAsCleanForTheYesNoQuestionAndUnknownForTheOther() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(any(Path.class), any(Path.class)))
          .thenThrow(new Processes.CommandFailed("git status in /wt failed (exit 128)"));
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();

      WorktreeChanges changes =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase);

      assertThat(changes.anyUncommitted(task)).isFalse();
      assertThat(changes.uncommitted(task)).isEmpty();
    }

    @Test
    void joinsEveryRepositorysTreeStateIntoOne() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(configService.project("web"))
          .thenReturn(new ProjectConfig("/web", "origin/main", "dev", List.of()));
      when(treeChanges.treeState(Path.of("/repo"), Path.of("/wt"))).thenReturn("a1");
      when(treeChanges.treeState(Path.of("/web"), Path.of("/wt-web"))).thenReturn("b2");
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("web", "/wt-web")))
              .build();

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .state(task))
          .contains("a1;b2;");
    }

    @Test
    void namesNoTreeStateWhereGitCouldNotReadOne() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.treeState(any(Path.class), any(Path.class)))
          .thenThrow(new Processes.CommandFailed("git status in /wt failed (exit 128)"));

      Optional<String> state =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .state(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(state).isEmpty();
    }
  }

  @Nested
  class ShipDecisions {
    @Test
    void findsNothingNewToShipWhereNoRepositoryHoldsWorkAndNoneIsInReview() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));

      boolean anythingNew =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .anythingNewToShip(
                  TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(anythingNew).isFalse();
    }

    @Test
    void shipsNothingNewWhereRequestIsOpenAndTheBranchIsPushedUnchanged() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(branchPosition.aheadOfTarget(Path.of("/repo"), Path.of("/wt"), "main")).thenReturn(true);
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(
                  List.of(
                      new TaskRepo("demo", "/wt", null, "https://host/demo/-/merge_requests/1")))
              .build();

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .anythingNewToShip(task))
          .isFalse();
    }

    @Test
    void shipsCommitTheRemoteBranchDoesNotHoldYet() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(branchPosition.unpublished(Path.of("/repo"), Path.of("/wt"))).thenReturn(true);

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .anythingNewToShip(
                      TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .isTrue();
    }

    @Test
    void shipsWhereGitCannotSayWhetherAnythingIsNew() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(branchPosition.unpublished(Path.of("/repo"), Path.of("/wt")))
          .thenThrow(new Processes.CommandFailed("git failed"));

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .anythingNewToShip(
                      TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .isTrue();
    }

    @Test
    void shipsAnUncommittedChangeNoRequestCarriesYet() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(true);

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .anythingNewToShip(
                      TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .isTrue();
    }

    @Test
    void namesThePushedTipOfOnlyTheRepositoriesCarryingRequest() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(configService.project("web"))
          .thenReturn(new ProjectConfig("/web", "origin/main", "dev", List.of()));
      when(branchPosition.pushedTip(Path.of("/web"), Path.of("/wt-web")))
          .thenReturn(Optional.of("b2"));
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(
                  List.of(
                      TaskRepo.of("demo", "/wt"),
                      TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/2")))
              .build();

      String tips =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .pushedTips(task);

      assertThat(tips).isEqualTo("web=b2");
    }

    @Test
    void namesNoPushedTipForMergedRequestWhoseBranchIsGoneFromTheHost() {
      when(configService.project("api"))
          .thenReturn(new ProjectConfig("/api", "origin/main", "dev", List.of()));
      when(configService.project("specs"))
          .thenReturn(new ProjectConfig("/specs", "origin/main", "dev", List.of()));
      when(branchPosition.pushedTip(Path.of("/api"), Path.of("/wt-api")))
          .thenReturn(Optional.of("a1"));
      when(branchPosition.pushedTip(Path.of("/specs"), Path.of("/wt-specs")))
          .thenReturn(Optional.empty());
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
              .repos(
                  List.of(
                      TaskRepo.of("api", "/wt-api").withMrUrl("http://mr/api"),
                      TaskRepo.of("specs", "/wt-specs")
                          .withMrUrl("http://mr/specs")
                          .withMergedByHost()))
              .build();

      String tips =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
              .pushedTips(task);

      assertThat(tips).isEqualTo("api=a1");
    }

    @Test
    void shipsNothingNewWhereMergedRequestsWorktreeIsOnlyOffItsPushedTip() {
      when(configService.project("specs"))
          .thenReturn(new ProjectConfig("/specs", "origin/main", "dev", List.of()));
      when(branchPosition.unpublished(Path.of("/specs"), Path.of("/wt-specs"))).thenReturn(true);
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
              .repos(
                  List.of(
                      TaskRepo.of("specs", "/wt-specs")
                          .withMrUrl("http://mr/specs")
                          .withMergedByHost()))
              .build();

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .anythingNewToShip(task))
          .isFalse();
    }

    @Test
    void shipsWhereMergedRequestsWorktreeHoldsOneCommitBeyondItsTarget() {
      when(configService.project("specs"))
          .thenReturn(new ProjectConfig("/specs", "origin/main", "dev", List.of()));
      when(branchPosition.aheadOfTarget(Path.of("/specs"), Path.of("/wt-specs"), "main"))
          .thenReturn(true);
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
              .repos(
                  List.of(
                      TaskRepo.of("specs", "/wt-specs")
                          .withMrUrl("http://mr/specs")
                          .withMergedByHost()))
              .build();

      assertThat(
              new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase)
                  .anythingNewToShip(task))
          .isTrue();
    }

    @Test
    void measuresNoGitForTaskStillPlanningInItsScratchFolder() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
              .repos(List.of(TaskRepo.of(null, "/scratch/ABC-1")))
              .build();
      WorktreeChanges changes =
          new WorktreeChanges(configService, treeChanges, branchPosition, stackedBase);

      assertThat(changes.state(task)).contains("");
      assertThat(changes.uncommitted(task)).contains(false);
      verifyNoInteractions(treeChanges, branchPosition);
    }
  }

  @Nested
  class TargetBranchOfOneTask {
    @Test
    void readsTheTargetBranchWithoutTheProjectsOwnRemote() {
      TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
      ProjectConfig project =
          TestProjectConfigBuilder.projectConfig()
              .withBaseBranch("upstream/main")
              .withRemote("upstream")
              .build();

      assertThat(TargetBranch.of(task, project)).isEqualTo("main");
    }
  }
}
