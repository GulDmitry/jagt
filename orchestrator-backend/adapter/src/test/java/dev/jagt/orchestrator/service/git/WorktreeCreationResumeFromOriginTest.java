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

class WorktreeCreationResumeFromOriginTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);
  private final BranchQueries queries = new BranchQueries(commands);

  @Test
  void resumesTheBranchAsOriginHoldsItWhenItMovedOnElsewhere() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "task work");
    GitRepos.git(runner, repo, "commit", "-qam", "work");
    Files.writeString(repo.resolve("f.txt"), "rebased onto the new release");
    GitRepos.git(runner, repo, "commit", "-qam", "rebased");
    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
    GitRepos.git(runner, repo, "reset", "--hard", "-q", "HEAD~1");
    GitRepos.git(runner, repo, "checkout", "-q", "main");

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("rebased onto the new release");
  }

  @Test
  void refusesToResumeBranchRewrittenOnOrigin() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "rebased onto the new release");
    GitRepos.git(runner, repo, "commit", "-qam", "rebased");
    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
    GitRepos.git(runner, repo, "reset", "--hard", "-q", "HEAD~1");
    Files.writeString(repo.resolve("f.txt"), "the commit only this machine has");
    GitRepos.git(runner, repo, "commit", "-qam", "local");
    GitRepos.git(runner, repo, "checkout", "-q", "main");

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("diverged");
    assertThat(dir.resolve("wt")).doesNotExist();
  }

  @Test
  void resumesPushedBranchWhoseTargetIsGoneFromOrigin() throws Exception {
    Path repo = GitScenariosModel.cloneWithPushedTask(runner, dir);

    creation.createWorktree(
        repo, dir.resolve("wt"), "ABC-1", "origin/release-that-was-deleted", BranchStrategy.RESUME);

    assertThat(dir.resolve("wt").resolve("task.txt")).exists();
  }

  @Test
  void resumesFromTheRequestsOwnBranchWhenThisMachineNeverHadIt() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "the work the request shows");
    GitRepos.git(runner, repo, "commit", "-qam", "work");
    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
    GitRepos.git(runner, repo, "checkout", "-q", "main");
    GitRepos.git(runner, repo, "branch", "-qD", "ABC-1");

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("the work the request shows");
  }

  @Test
  void resumesTheBranchWhenTheRequestTargetsBaseThatNoLongerExists() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

    creation.createWorktree(
        repo, dir.resolve("wt"), "ABC-1", "origin/deleted-base", BranchStrategy.RESUME);

    assertThat(dir.resolve("wt")).isDirectory();
    assertThat(
            runner
                .run(
                    dir.resolve("wt"),
                    Duration.ofSeconds(30),
                    List.of("git", "branch", "--show-current"))
                .stdout()
                .strip())
        .isEqualTo("ABC-1");
  }

  @Test
  void resumesBranchHoldingCommitsOriginHasNeverSeen() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
    Files.writeString(repo.resolve("local.txt"), "only on this machine");
    GitRepos.commit(runner, repo, "local");
    GitRepos.git(runner, repo, "checkout", "-q", "main");

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(dir.resolve("wt").resolve("local.txt")).hasContent("only on this machine");
  }

  @Test
  void readsBranchAtOriginAsPresentOnlyOnceItWasPushed() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "branch", "ABC-1");

    assertThat(queries.remoteBranchExists(repo, "ABC-1")).isFalse();

    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");

    assertThat(queries.remoteBranchExists(repo, "ABC-1")).isTrue();
  }
}
