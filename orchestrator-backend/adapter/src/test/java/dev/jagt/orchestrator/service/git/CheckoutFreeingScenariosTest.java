package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckoutFreeingScenariosTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);

  @Test
  void freesTheBaseRepositoryWhenItStillHoldsTheBranchThisTaskNeeds() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(
            runner.run(repo, Duration.ofSeconds(30), List.of("git", "worktree", "list")).stdout())
        .contains("(detached HEAD)")
        .containsPattern("wt +\\w+ \\[ABC-1]");
  }

  @Test
  void refusesWhenTheCheckoutHoldingTheBranchHasUncommittedWork() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "work nobody committed");

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("uncommitted changes");
    assertThat(dir.resolve("wt")).doesNotExist();
    assertThat(
            runner
                .run(repo, Duration.ofSeconds(30), List.of("git", "branch", "--show-current"))
                .stdout()
                .strip())
        .isEqualTo("ABC-1");
  }

  @Test
  void freesTheBaseRepositoryBeforeDeletingTheBranchItStillHolds() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

    creation.createWorktree(
        repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RECREATE);

    assertThat(dir.resolve("wt")).isDirectory();
    assertThat(
            runner
                .run(
                    repo,
                    Duration.ofSeconds(30),
                    List.of("git", "log", "-1", "--format=%s", "ABC-1"))
                .stdout())
        .contains("init");
  }

  @Test
  void freesCheckoutThatOnlyHasUntrackedFilesInIt() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("scratch.txt"), "never added to git");

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(dir.resolve("wt")).isDirectory();
    assertThat(repo.resolve("scratch.txt")).exists();
  }

  @Test
  void leavesTheFilesOfTheFreedCheckoutExactlyAsTheyWere() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "the branch's own content");
    runner.run(repo, Duration.ofSeconds(30), List.of("git", "add", "."));
    runner.run(
        repo,
        Duration.ofSeconds(30),
        List.of(
            "git",
            "-c",
            "user.email=t@t",
            "-c",
            "user.name=t",
            "commit",
            "-qm",
            "on the branch only"));

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(repo.resolve("f.txt")).content().isEqualTo("the branch's own content");
  }
}
