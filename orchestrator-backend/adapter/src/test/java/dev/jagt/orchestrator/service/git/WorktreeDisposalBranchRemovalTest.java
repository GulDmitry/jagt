package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeDisposalBranchRemovalTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);
  private final BranchQueries queries = new BranchQueries(commands);
  private final WorktreeDisposal disposal = GitServicesModel.disposal(commands, runner);

  @Test
  void removesTheResumedWorktreeAndKeepsTheBranchWhenThePushBackIsRefused() throws Exception {
    Path repo = GitScenariosModel.cloneWithPushedTask(runner, dir);
    GitScenariosModel.shipRelease(runner, repo);
    GitScenariosModel.refusePushes(runner, repo, dir);

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("push was refused")
        .hasMessageContaining("the rebase was undone");
    assertThat(dir.resolve("wt")).doesNotExist();
    assertThat(queries.branchExists(repo, "ABC-1")).isTrue();
  }

  @Test
  void removesTheWorktreeAndTheBranchItCutWhenResumeFromOriginCannotPushBack() throws Exception {
    Path repo = GitScenariosModel.cloneWithPushedTask(runner, dir);
    GitRepos.git(runner, repo, "branch", "-qD", "ABC-1");
    GitScenariosModel.shipRelease(runner, repo);
    GitScenariosModel.refusePushes(runner, repo, dir);

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("push was refused");
    assertThat(dir.resolve("wt")).doesNotExist();
    assertThat(queries.branchExists(repo, "ABC-1")).isFalse();
  }

  @Test
  void removesTheDeployWorktreeAndItsBranchWhenOneIsWaiting() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    Path deploy = dir.resolve("data/tasks/ABC-1/worktrees/repo-deploy");
    GitRepos.git(
        runner,
        repo,
        "worktree",
        "add",
        "-q",
        "-b",
        TaskBranches.deploy("ABC-1"),
        deploy.toString(),
        "origin/main");

    disposal.removeDeployWorktreeIfPresent(repo, deploy, "ABC-1");

    assertThat(deploy).doesNotExist();
    assertThat(queries.branchExists(repo, TaskBranches.deploy("ABC-1"))).isFalse();
  }

  @Test
  void warnsWhereGitCouldNotDeleteTheBranchItWasAskedTo() throws Exception {
    Path repo = GitRepos.emptyRepo(runner, dir);
    Path notWorktree = Files.createDirectories(dir.resolve("leftover"));

    try (FakeLogCapture log = new FakeLogCapture(WorktreeDisposal.class)) {
      disposal.removeWorktree(
          repo,
          notWorktree,
          "ABC-404",
          new Teardown("api", "ABC-404", List.of(), Duration.ofMinutes(1)));

      assertThat(log.events())
          .filteredOn(event -> "git branch delete failed".equals(event.getMessage()))
          .extracting(ILoggingEvent::getLevel)
          .containsExactly(Level.WARN);
    }
  }
}
