package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeCreationResumeCommitsTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);
  private final BranchQueries queries = new BranchQueries(commands);

  @Test
  void readsLeftoverBranchAsHoldingWorkOnlyOnceItCarriesCommitTheBaseLacks() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "branch", "ABC-1");

    assertThat(queries.holdsOwnCommits(repo, "ABC-1", "origin/main")).isFalse();

    GitRepos.git(runner, repo, "checkout", "-q", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "changed");
    GitRepos.git(runner, repo, "commit", "-qam", "ABC-1 Widen the column");

    assertThat(queries.holdsOwnCommits(repo, "ABC-1", "origin/main")).isTrue();
  }

  @Test
  void readsLeftoverBranchAsHoldingWorkWhenOnlyItsCopyAtOriginCarriesCommit() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "changed");
    GitRepos.git(runner, repo, "commit", "-qam", "ABC-1 Widen the column");
    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
    GitRepos.git(runner, repo, "checkout", "-q", "main");
    GitRepos.git(runner, repo, "branch", "-qf", "ABC-1", "main");
    GitRepos.git(runner, repo, "fetch", "-q", "origin");

    assertThat(queries.holdsOwnCommits(repo, "ABC-1", "origin/main")).isTrue();
  }

  @Test
  void keepsExistingCommitsWhenReopenedTicketResumesItsBranch() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "task work");
    GitRepos.git(runner, repo, "commit", "-qam", "work");
    GitRepos.git(runner, repo, "checkout", "-q", "main");

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("task work");
  }

  @Test
  void replaysResumedBranchOnTheTargetItMergesIntoAndPushesItBack() throws Exception {
    Path repo = GitScenariosModel.cloneWithPushedTask(runner, dir);
    GitScenariosModel.shipRelease(runner, repo);

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(dir.resolve("wt").resolve("release.txt")).exists();
    assertThat(
            GitRepos.git(runner, dir.resolve("wt"), "rev-list", "--count", "origin/ABC-1..ABC-1")
                .stdout()
                .strip())
        .isEqualTo("0");
  }

  @Test
  void leavesConflictingResumeRebaseStandingForTheSessionToResolve() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "what the task made of it");
    GitRepos.git(runner, repo, "commit", "-qam", "work");
    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
    GitRepos.git(runner, repo, "checkout", "-q", "main");
    Files.writeString(repo.resolve("f.txt"), "what the release made of it");
    GitRepos.git(runner, repo, "commit", "-qam", "release");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(GitRepos.git(runner, dir.resolve("wt"), "status", "--porcelain").stdout())
        .contains("UU f.txt");
    assertThat(
            GitRepos.git(
                    runner,
                    dir,
                    "--git-dir",
                    GitRepos.originOf(dir, "repo").toString(),
                    "log",
                    "-1",
                    "--format=%s",
                    "ABC-1")
                .stdout()
                .strip())
        .isEqualTo("work");
  }

  @Test
  void leavesTheResumedBranchWithoutAnUpstreamEvenWhenItWasPushedWithOne() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    GitRepos.git(runner, repo, "push", "-q", "-u", "origin", "ABC-1");
    GitRepos.git(runner, repo, "checkout", "-q", "main");

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

    assertThat(
            GitRepos.git(runner, dir.resolve("wt"), "rev-parse", "--abbrev-ref", "ABC-1@{upstream}")
                .exitCode())
        .isNotZero();
  }

  @Test
  void refusesResumeWhoseRebaseOntoTheTargetCannotStart() throws Exception {
    Path repo = GitScenariosModel.cloneWithPushedTask(runner, dir);
    GitScenariosModel.shipRelease(runner, repo);
    Path hook = repo.resolve(".git/hooks/pre-rebase");
    Files.writeString(hook, "#!/bin/sh\nexit 1\n");
    Files.setPosixFilePermissions(hook, PosixFilePermissions.fromString("rwxr-xr-x"));

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Rebasing 'ABC-1' onto origin/main failed");
  }
}
