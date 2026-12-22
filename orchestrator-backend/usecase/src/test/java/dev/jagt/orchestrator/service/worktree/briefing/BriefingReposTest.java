package dev.jagt.orchestrator.service.worktree.briefing;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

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
}
