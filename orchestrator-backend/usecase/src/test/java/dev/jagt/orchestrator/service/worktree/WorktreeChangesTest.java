package dev.jagt.orchestrator.service.worktree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.TestProjectConfigBuilder;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.service.git.TreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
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
  private final DiffReads diffReads = mock(DiffReads.class);
  private final ChangedFiles changedFiles = mock(ChangedFiles.class);

  @Nested
  class UncommittedAndHeldWork {
    @Test
    void holdsWorkWhereItsOnlyChangeIsNewFileNotYetCommitted() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(true);

      boolean holdsWork =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .holdsWork("demo", "/wt", "main");

      assertThat(holdsWork).isTrue();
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
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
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
          TaskState.builder(
                  List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("web", "/wt-web")),
                  TaskStatus.REVIEW_PENDING)
              .build();

      WorktreeChanges changes =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles);

      assertThat(changes.uncommitted(task)).contains(true);
      assertThat(changes.anyUncommitted(task)).isTrue();
    }

    @Test
    void findsNoUncommittedChangesWhereEveryRepositoryIsClean() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(false);
      TaskState task = TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build();

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .uncommitted(task))
          .contains(false);
    }

    @Test
    void holdsNoWorkWhereTheWorktreeIsCleanAndNothingIsAheadOfItsTarget() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .holdsWork("demo", "/wt", "main"))
          .isFalse();
    }

    @Test
    void holdsWorkWhereCommitsAreAheadOfTheTargetThoughTheWorktreeIsClean() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(branchPosition.aheadOfTarget(Path.of("/repo"), Path.of("/wt"), "main")).thenReturn(true);

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .holdsWork("demo", "/wt", "main"))
          .isTrue();
    }
  }

  @Nested
  class TreeStateReads {
    @Test
    void namesWhyRepositorysDiffCouldNotBeReadRatherThanQuotingNothing() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(any(Path.class), any(Path.class), any(String.class)))
          .thenThrow(new Processes.CommandFailed("git merge-base in /wt failed (exit 1)"));

      String diff =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .diff(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff)
          .isEqualTo("# demo\njagt could not read it: git merge-base in /wt failed (exit 1)\n");
    }

    @Test
    void namesNoChangedPathsWhereGitCouldNotReadThemRatherThanFindingNone() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(changedFiles.changedPaths(any(Path.class), any(Path.class), any(String.class)))
          .thenThrow(new Processes.CommandFailed("git merge-base in /wt failed (exit 1)"));

      var paths =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .paths(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(paths).isEmpty();
    }

    @Test
    void readsAgentFileLinesGitCannotCountAsUnknownRatherThanNone() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(changedFiles.agentFileLinesAdded(any(Path.class), any(Path.class), any(String.class)))
          .thenThrow(new Processes.CommandFailed("git merge-base in /wt failed (exit 1)"));

      Optional<Integer> added =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .agentFileLinesAdded(
                  TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(added).isEmpty();
    }

    @Test
    void readsWorktreeGitCannotAnswerForAsCleanForTheYesNoQuestionAndUnknownForTheOther() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(any(Path.class), any(Path.class)))
          .thenThrow(new Processes.CommandFailed("git status in /wt failed (exit 128)"));
      TaskState task = TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build();

      WorktreeChanges changes =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles);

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
          TaskState.builder(
                  List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("web", "/wt-web")),
                  TaskStatus.REVIEW_PENDING)
              .build();

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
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
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .state(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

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
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .anythingNewToShip(
                  TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(anythingNew).isFalse();
    }

    @Test
    void shipsNothingNewWhereRequestIsOpenAndTheBranchIsPushedUnchanged() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(branchPosition.aheadOfTarget(Path.of("/repo"), Path.of("/wt"), "main")).thenReturn(true);
      TaskState task =
          TaskState.builder(
                  List.of(
                      new TaskRepo("demo", "/wt", null, "https://host/demo/-/merge_requests/1")),
                  TaskStatus.REVIEW_PENDING)
              .build();

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .anythingNewToShip(task))
          .isFalse();
    }

    @Test
    void shipsCommitTheRemoteBranchDoesNotHoldYet() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(branchPosition.unpublished(Path.of("/repo"), Path.of("/wt"))).thenReturn(true);

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .anythingNewToShip(
                      TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .isTrue();
    }

    @Test
    void shipsWhereGitCannotSayWhetherAnythingIsNew() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(branchPosition.unpublished(Path.of("/repo"), Path.of("/wt")))
          .thenThrow(new Processes.CommandFailed("git failed"));

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .anythingNewToShip(
                      TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .isTrue();
    }

    @Test
    void shipsAnUncommittedChangeNoRequestCarriesYet() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(treeChanges.hasUncommittedChanges(Path.of("/repo"), Path.of("/wt"))).thenReturn(true);

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .anythingNewToShip(
                      TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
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
          TaskState.builder(
                  List.of(
                      TaskRepo.of("demo", "/wt"),
                      TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/2")),
                  TaskStatus.REVIEW_PENDING)
              .build();

      String tips =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .pushedTips(task);

      assertThat(tips).isEqualTo("web=b2");
    }

    @Test
    void measuresNoGitForTaskStillPlanningInItsScratchFolder() {
      TaskState task =
          TaskState.builder(List.of(TaskRepo.of(null, "/scratch/ABC-1")), TaskStatus.IN_PROGRESS)
              .build();
      WorktreeChanges changes =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles);

      assertThat(changes.state(task)).contains("");
      assertThat(changes.uncommitted(task)).contains(false);
      verifyNoInteractions(treeChanges, branchPosition, diffReads, changedFiles);
    }
  }

  @Nested
  class DiffQuoting {
    @Test
    void quotesNoDiffTooLargeForPromptSoEachRoleReadsItItself() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(any(Path.class), any(Path.class), any(String.class)))
          .thenReturn("+x".repeat(50_001));

      String diff =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .diff(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff).isEmpty();
    }

    @Test
    void quotesEachRepositorysChangesUnderItsProjectName() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(Path.of("/repo"), Path.of("/wt"), "origin/main"))
          .thenReturn("+added\n");

      String diff =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .diff(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff).isEqualTo("# demo\n+added\n");
    }

    @Test
    void quotesDiffOfExactlyTheLargestSizePromptTakes() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(any(Path.class), any(Path.class), any(String.class)))
          .thenReturn("+".repeat(99_993));

      String diff =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .diff(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff).hasSize(100_000);
    }

    @Test
    void namesEachRepositorysChangedPathsByProject() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(changedFiles.changedPaths(Path.of("/repo"), Path.of("/wt"), "origin/main"))
          .thenReturn(List.of("a.txt", "b.txt"));

      var paths =
          new WorktreeChanges(configService, treeChanges, branchPosition, diffReads, changedFiles)
              .paths(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(paths).contains(Map.of("demo", List.of("a.txt", "b.txt")));
    }

    @Test
    void joinsEveryRepositorysOwnDiffIntoOne() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.ownDiffId(Path.of("/repo"), Path.of("/wt"), "origin/main"))
          .thenReturn(Optional.of("d1"));

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .ownDiff(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .contains("d1;");
    }

    @Test
    void namesNoOwnDiffWhereOneRepositoryCannotSayWhatItsOwnIs() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.ownDiffId(any(Path.class), any(Path.class), any(String.class)))
          .thenReturn(Optional.empty());

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .ownDiff(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .isEmpty();
    }

    @Test
    void namesNoOwnDiffWhereGitCouldNotReadOne() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.ownDiffId(any(Path.class), any(Path.class), any(String.class)))
          .thenThrow(new Processes.CommandFailed("git merge-base in /wt failed (exit 1)"));

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .ownDiff(TaskState.builder("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .isEmpty();
    }
  }

  @Nested
  class AgentLinesAndTarget {
    @Test
    void addsUpTheAgentFileLinesEveryRepositoryTookOn() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(configService.project("web"))
          .thenReturn(new ProjectConfig("/web", "origin/main", "dev", List.of()));
      when(changedFiles.agentFileLinesAdded(Path.of("/repo"), Path.of("/wt"), "origin/main"))
          .thenReturn(2);
      when(changedFiles.agentFileLinesAdded(Path.of("/web"), Path.of("/wt-web"), "origin/main"))
          .thenReturn(1);
      TaskState task =
          TaskState.builder(
                  List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("web", "/wt-web")),
                  TaskStatus.REVIEW_PENDING)
              .build();

      assertThat(
              new WorktreeChanges(
                      configService, treeChanges, branchPosition, diffReads, changedFiles)
                  .agentFileLinesAdded(task))
          .contains(3);
    }

    @Test
    void readsTheTargetBranchWithoutTheProjectsOwnRemote() {
      TaskState task = TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS).build();
      ProjectConfig project =
          TestProjectConfigBuilder.projectConfig()
              .withBaseBranch("upstream/main")
              .withRemote("upstream")
              .build();

      assertThat(WorktreeChanges.targetBranch(task, project)).isEqualTo("main");
    }
  }
}
