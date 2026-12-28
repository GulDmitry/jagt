package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeCreationRefusalsTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);

  @Test
  void refusesWorktreeCreationWhenTicketBranchSurvivedPreviousRun() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "branch", "ABC-1");

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.FRESH))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("recreate")
        .hasMessageContaining("resume");
  }

  @Test
  void refusesTheWorktreeCutNamingGitsOwnWordsWhenGitFailsToAddIt() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    Processes failing =
        ScriptedProcesses.answering(
            List.of("git", "worktree", "add"),
            new Processes.Result(128, "", "fatal: invalid reference: origin/gone"));
    WorktreeCreation failingCreation =
        GitServicesModel.creation(GitServicesModel.commands(failing), failing);
    Path worktree = dir.resolve("wt");

    assertThatThrownBy(() ->
            failingCreation.createWorktree(
                repo, worktree, "ABC-1", "origin/main", BranchStrategy.FRESH))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage(
            "git worktree add "
                + worktree
                + " failed (exit 128): fatal: invalid reference: origin/gone");
    assertThat(worktree).doesNotExist();
  }

  @Test
  void failsWithItsOwnCauseAloneWhenRecreatingBranchNobodyHadCheckedOut() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "branch", "ABC-1");
    Path notDirectory = Files.writeString(dir.resolve("in-the-way"), "");

    Throwable failure =
        catchThrowable(() ->
            creation.createWorktree(
                repo, notDirectory.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RECREATE));

    assertThat(failure).isInstanceOf(RuntimeException.class).hasNoSuppressedExceptions();
  }
}
