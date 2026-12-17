package dev.jagt.orchestrator.service.worktree.change;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class WorktreeDiffsTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final DiffReads diffReads = mock(DiffReads.class);
  private final ChangedFiles changedFiles = mock(ChangedFiles.class);

  @Nested
  class DiffQuoting {
    @Test
    void namesWhyRepositorysDiffCouldNotBeReadRatherThanQuotingNothing() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(any(Path.class), any(Path.class), any(String.class)))
          .thenThrow(new Processes.CommandFailed("git merge-base in /wt failed (exit 1)"));

      String diff =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .diff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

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
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .paths(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(paths).isEmpty();
    }

    @Test
    void readsAgentFileLinesGitCannotCountAsUnknownRatherThanNone() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(changedFiles.agentFileLinesAdded(any(Path.class), any(Path.class), any(String.class)))
          .thenThrow(new Processes.CommandFailed("git merge-base in /wt failed (exit 1)"));

      Optional<Integer> added =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .agentFileLinesAdded(
                  TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(added).isEmpty();
    }

    @Test
    void quotesNoDiffTooLargeForPromptSoEachRoleReadsItItself() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(any(Path.class), any(Path.class), any(String.class)))
          .thenReturn("+x".repeat(50_001));

      String diff =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .diff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff).isEmpty();
    }

    @Test
    void quotesEachRepositorysChangesUnderItsProjectName() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(Path.of("/repo"), Path.of("/wt"), "origin/main"))
          .thenReturn("+added\n");

      String diff =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .diff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff).isEqualTo("# demo\n+added\n");
    }

    @Test
    void quotesDiffOfExactlyTheLargestSizePromptTakes() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(any(Path.class), any(Path.class), any(String.class)))
          .thenReturn("+".repeat(99_993));

      String diff =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .diff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff).hasSize(100_000);
    }

    @Test
    void namesEachRepositorysChangedPathsByProject() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(changedFiles.changedPaths(Path.of("/repo"), Path.of("/wt"), "origin/main"))
          .thenReturn(List.of("a.txt", "b.txt"));

      var paths =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .paths(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(paths).contains(Map.of("demo", List.of("a.txt", "b.txt")));
    }

    @Test
    void joinsEveryRepositorysOwnDiffIntoOne() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.ownDiffId(Path.of("/repo"), Path.of("/wt"), "origin/main"))
          .thenReturn(Optional.of("d1"));

      assertThat(
              new WorktreeDiffs(configService, diffReads, changedFiles)
                  .ownDiff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .contains("d1;");
    }

    @Test
    void namesNoOwnDiffWhereOneRepositoryCannotSayWhatItsOwnIs() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.ownDiffId(any(Path.class), any(Path.class), any(String.class)))
          .thenReturn(Optional.empty());

      assertThat(
              new WorktreeDiffs(configService, diffReads, changedFiles)
                  .ownDiff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .isEmpty();
    }

    @Test
    void namesNoOwnDiffWhereGitCouldNotReadOne() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.ownDiffId(any(Path.class), any(Path.class), any(String.class)))
          .thenThrow(new Processes.CommandFailed("git merge-base in /wt failed (exit 1)"));

      assertThat(
              new WorktreeDiffs(configService, diffReads, changedFiles)
                  .ownDiff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build()))
          .isEmpty();
    }
  }

  @Nested
  class AgentLines {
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
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("web", "/wt-web")))
              .build();

      assertThat(
              new WorktreeDiffs(configService, diffReads, changedFiles).agentFileLinesAdded(task))
          .contains(3);
    }
  }
}
