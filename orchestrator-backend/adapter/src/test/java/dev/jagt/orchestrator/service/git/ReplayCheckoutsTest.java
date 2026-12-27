package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplayCheckoutsTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final ReplayCheckouts checkouts =
      new ReplayCheckouts(commands, GitServicesModel.removal(commands, runner), runner);
  private Path repo;
  private ProjectConfig project;
  private String baseTip;
  private String branchTip;

  @BeforeEach
  void repositoryWithBranchAheadOfMain() throws Exception {
    repo = GitRepos.clone(runner, dir, "repo", "base");
    project = new ProjectConfig(repo.toString(), "origin/main", "dev", List.of());
    baseTip = GitRepos.git(runner, repo, "rev-parse", "HEAD").stdout().trim();
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "task");
    Files.writeString(repo.resolve("f.txt"), "defect");
    GitRepos.commit(runner, repo, "defect");
    branchTip = GitRepos.git(runner, repo, "rev-parse", "HEAD").stdout().trim();
    GitRepos.git(runner, repo, "push", "-q", "origin", "task");
  }

  @Test
  void findsTheCommitTheBranchLeftTheBaseBranchAt() {
    assertThat(checkouts.baseOf(project, branchTip)).isEqualTo(baseTip);
  }

  @Test
  void showsWhatTheBranchChangedAndCutsItAtTheLimit() {
    assertThat(checkouts.diff(project, baseTip, branchTip, 10_000)).contains("-base", "+defect");
    assertThat(checkouts.diff(project, baseTip, branchTip, 5)).hasSize(5);
  }

  @Test
  void runsTheCommandOnTheCommitWithTheGivenFilesWrittenOverItAndLeavesNoCheckout() {
    Path cut = dir.resolve("cut");

    Processes.Result result =
        checkouts.run(
            project,
            baseTip,
            Map.of("docs/rules/new.md", "added"),
            cut,
            Duration.ofSeconds(30),
            List.of("cat", "f.txt", "docs/rules/new.md"));

    assertThat(result.stdout()).isEqualTo("baseadded");
    assertThat(cut).doesNotExist();
    assertThat(GitRepos.git(runner, repo, "status", "--porcelain").stdout()).isEmpty();
  }

  @Test
  void answersTheExitOfTheCommandWhereItFailsOnTheCommit() {
    Processes.Result result =
        checkouts.run(
            project,
            branchTip,
            Map.of("a.txt", "x"),
            dir.resolve("cut"),
            Duration.ofSeconds(30),
            List.of("grep", "-q", "base", "f.txt"));

    assertThat(result.exitCode()).isEqualTo(1);
  }
}
