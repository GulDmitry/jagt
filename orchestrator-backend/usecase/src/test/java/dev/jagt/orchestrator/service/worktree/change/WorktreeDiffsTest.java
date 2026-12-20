package dev.jagt.orchestrator.service.worktree.change;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.service.git.Changes;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.service.git.Totals;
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
  class LargeDiffQuoting {
    @Test
    void quotesTotalsAndTheFilesThatFitWithTheOmittedTotalsWhenDiffPastCapForPrompt() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      String first = "diff --git a/a.txt b/a.txt\n@@ -1 +1 @@\n-old\n+new\n";
      String second =
          "diff --git a/b.txt b/b.txt\n@@ -1 +1,2 @@\n-old\n+" + "y".repeat(60_000) + "\n+z\n";
      String third = "diff --git a/c.txt b/c.txt\n@@ -1 +1 @@\n-old\n+" + "w".repeat(60_000) + "\n";
      when(diffReads.changesSince(Path.of("/repo"), Path.of("/wt"), "origin/main", 100_000))
          .thenReturn(
              new Changes(
                  (first + second + third).substring(0, 100_000),
                  true,
                  new Totals(3, 5, 4),
                  List.of()));

      String diff =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .diff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff)
          .startsWith("# demo: 3 files, +5 -4\n" + first + second)
          .endsWith("omitted: 1 files, +2 -2\n")
          .doesNotContain("c.txt");
    }

    @Test
    void quotesEachOfTwoRepositoriesWithinItsShareWhenTogetherPastCapForPrompt() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(configService.project("other"))
          .thenReturn(new ProjectConfig("/other", "origin/main", "dev", List.of()));
      String small = "diff --git a/a.txt b/a.txt\n@@ -1 +1 @@\n-old\n+new\n";
      String large = "diff --git a/b.txt b/b.txt\n@@ -1 +1 @@\n-old\n+" + "y".repeat(60_000) + "\n";
      when(diffReads.changesSince(Path.of("/repo"), Path.of("/wt"), "origin/main", 100_000))
          .thenReturn(new Changes(small + large, false, Totals.NONE, List.of()));
      when(diffReads.changesSince(Path.of("/other"), Path.of("/wt2"), "origin/main", 100_000))
          .thenReturn(new Changes(small + large, false, Totals.NONE, List.of()));

      String diff =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .diff(
                  TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                      .repos(List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("other", "/wt2")))
                      .build());

      assertThat(diff)
          .contains("# demo: 2 files, +2 -2\n" + small + "omitted: 1 files, +1 -1\n")
          .contains("# other: 2 files, +2 -2\n" + small + "omitted: 1 files, +1 -1\n");
    }

    @Test
    void quotesDiffOfExactlyTheLargestSizePromptTakesWhole() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(any(Path.class), any(Path.class), any(String.class), anyInt()))
          .thenReturn(new Changes("+".repeat(99_993), false, Totals.NONE, List.of()));

      String diff =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .diff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff).hasSize(100_000).startsWith("# demo\n+++");
    }
  }

  @Nested
  class DiffQuoting {
    @Test
    void namesWhyRepositorysDiffCouldNotBeReadRatherThanQuotingNothing() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(any(Path.class), any(Path.class), any(String.class), anyInt()))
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
    void quotesEachRepositorysChangesUnderItsProjectName() {
      when(configService.project("demo"))
          .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
      when(diffReads.changesSince(Path.of("/repo"), Path.of("/wt"), "origin/main", 100_000))
          .thenReturn(new Changes("+added\n", false, Totals.NONE, List.of("n.txt")));

      String diff =
          new WorktreeDiffs(configService, diffReads, changedFiles)
              .diff(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(diff).isEqualTo("# demo\n+added\nNew files, not in the diff: n.txt\n");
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
