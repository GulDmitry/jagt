package dev.jagt.orchestrator.service.worktree.change;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.Changes;
import dev.jagt.orchestrator.service.git.CommitReads;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.service.git.Totals;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RoundDiffsTest {

  private static final String CHANGE = "diff --git a/a.txt b/a.txt\n@@ -1 +1 @@\n-old\n+new\n";

  private final ConfigService configService = mock(ConfigService.class);
  private final DiffReads diffReads = mock(DiffReads.class);
  private final CommitReads commits = mock(CommitReads.class);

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
        new RoundDiffs(new WorktreeRepos(configService), diffReads, commits)
            .diffRead(
                TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build(), Map.of())
            .text();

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
        new RoundDiffs(new WorktreeRepos(configService), diffReads, commits)
            .diffRead(
                TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                    .repos(List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("other", "/wt2")))
                    .build(),
                Map.of())
            .text();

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
        new RoundDiffs(new WorktreeRepos(configService), diffReads, commits)
            .diffRead(
                TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build(), Map.of())
            .text();

    assertThat(diff).hasSize(100_000).startsWith("# demo\n+++");
  }

  @Test
  void namesWhyRepositorysDiffCouldNotBeReadRatherThanQuotingNothing() {
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
    when(diffReads.changesSince(any(Path.class), any(Path.class), any(String.class), anyInt()))
        .thenThrow(new Processes.CommandFailed("git merge-base in /wt failed (exit 1)"));

    String diff =
        new RoundDiffs(new WorktreeRepos(configService), diffReads, commits)
            .diffRead(
                TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build(), Map.of())
            .text();

    assertThat(diff)
        .isEqualTo("# demo\njagt could not read it: git merge-base in /wt failed (exit 1)\n");
  }

  @Test
  void quotesEachRepositorysChangesUnderItsProjectName() {
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
    when(diffReads.changesSince(Path.of("/repo"), Path.of("/wt"), "origin/main", 100_000))
        .thenReturn(new Changes("+added\n", false, Totals.NONE, List.of("n.txt")));

    String diff =
        new RoundDiffs(new WorktreeRepos(configService), diffReads, commits)
            .diffRead(
                TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build(), Map.of())
            .text();

    assertThat(diff).isEqualTo("# demo\n+added\nNew files, not in the diff: n.txt\n");
  }

  @Test
  void quotesOnlyTheChangesSinceTheJudgedCommitThenTheWholeDiffsStatWhereItStillStands() {
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
    when(commits.changesSince(Path.of("/repo"), Path.of("/wt"), "abc1234", 100_000))
        .thenReturn(Optional.of(new Changes(CHANGE, false, Totals.NONE, List.of())));
    when(diffReads.statSince(Path.of("/repo"), Path.of("/wt"), "origin/main"))
        .thenReturn(" a.txt | 2 +-\n b.txt | 9 +++++++++\n");

    String diff =
        new RoundDiffs(new WorktreeRepos(configService), diffReads, commits)
            .diffRead(
                TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build(),
                Map.of("demo", "abc1234"))
            .text();

    assertThat(diff)
        .isEqualTo(
            "# demo since the last reviewed round, commit abc1234\n"
                + CHANGE
                + "The whole diff since the base, per repository:\n"
                + "# demo\n a.txt | 2 +-\n b.txt | 9 +++++++++\n");
  }

  @Test
  void quotesTheWholeDiffWhereTheJudgedCommitIsNoAncestorAnyMore() {
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
    when(commits.changesSince(Path.of("/repo"), Path.of("/wt"), "abc1234", 100_000))
        .thenReturn(Optional.empty());
    when(diffReads.changesSince(Path.of("/repo"), Path.of("/wt"), "origin/main", 100_000))
        .thenReturn(new Changes(CHANGE, false, Totals.NONE, List.of()));

    String diff =
        new RoundDiffs(new WorktreeRepos(configService), diffReads, commits)
            .diffRead(
                TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build(),
                Map.of("demo", "abc1234"))
            .text();

    assertThat(diff).isEqualTo("# demo\n" + CHANGE);
  }

  @Test
  void namesEachRepositorysHeadByProject() {
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
    when(commits.head(Path.of("/repo"), Path.of("/wt"))).thenReturn("abc1234");

    Map<String, String> heads =
        new RoundDiffs(new WorktreeRepos(configService), diffReads, commits)
            .heads(TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());

    assertThat(heads).containsExactlyEntriesOf(Map.of("demo", "abc1234"));
  }
}
