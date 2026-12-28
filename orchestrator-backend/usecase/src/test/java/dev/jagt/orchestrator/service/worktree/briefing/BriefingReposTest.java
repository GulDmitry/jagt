package dev.jagt.orchestrator.service.worktree.briefing;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BriefingReposTest {

  private final NewRepo web =
      new NewRepo(
          "web",
          new ProjectConfig("/repo/web", "origin/main", null, List.of()),
          Path.of("/repo/web"),
          Path.of("/w/ABC-42"),
          Path.of("/repo/web/.git"),
          "origin/main",
          "git@host:g/web.git",
          true);

  @Test
  void tellsToReadThroughGitAndToAskForTheProjectItChanges() {
    ProjectConfig api = new ProjectConfig("/repo/api", "origin/develop", null, List.of());

    String askable = BriefingRepos.askable(Map.of("api", api), List.of(web));

    assertThat(askable)
        .contains("through git on its base branch (grep, show, log, ls-tree)")
        .contains("never a checkout or a write there")
        .contains("asked for with needsProject");
  }

  @ParameterizedTest
  @CsvSource(
      value = {"52, 51, '  - … 2 more projects'", "50, 50, ''"},
      quoteCharacter = '\'')
  void listsFiftyOtherProjectsAtMostAndCountsTheRest(int configured, long lines, String rest) {
    Map<String, ProjectConfig> projects =
        IntStream.range(0, configured)
            .boxed()
            .collect(
                Collectors.toMap(
                    index -> "p" + index,
                    _ -> new ProjectConfig("/p", "origin/main", "dev", List.of()),
                    (first, _) -> first,
                    TreeMap::new));

    String askable = BriefingRepos.askable(projects, List.of());

    assertThat(askable.lines().filter(line -> line.startsWith("  - ")).count()).isEqualTo(lines);
    assertThat(
            askable
                .lines()
                .filter(line -> line.endsWith("more projects"))
                .collect(Collectors.joining()))
        .isEqualTo(rest);
  }

  @Test
  void listsEveryOtherProjectWhereThereAreFewerThanTheCap() {
    Map<String, ProjectConfig> projects =
        Map.of("api", new ProjectConfig("/api", "origin/main", "dev", List.of()));

    assertThat(BriefingRepos.askable(projects, List.of()))
        .contains("`api` — read at /api on origin/main")
        .doesNotContain("more projects");
  }
}
