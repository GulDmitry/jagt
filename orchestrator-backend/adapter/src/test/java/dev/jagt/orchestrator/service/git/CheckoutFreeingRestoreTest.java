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

class CheckoutFreeingRestoreTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);
  private final BranchQueries queries = new BranchQueries(commands);
  private final CheckoutFreeing freeing = new CheckoutFreeing(commands, queries);

  @Test
  void leavesTheCheckoutAloneWhenItRefusesAnExistingBranch() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.FRESH))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(
            runner
                .run(repo, Duration.ofSeconds(30), List.of("git", "branch", "--show-current"))
                .stdout()
                .strip())
        .isEqualTo("ABC-1");
  }

  @Test
  void putsTheCheckoutBackWhenTheWorktreeItWasFreedForCannotBeCut() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

    Path blockingFile = Files.writeString(dir.resolve("in-the-way"), "");

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, blockingFile.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
        .isInstanceOf(RuntimeException.class);

    assertThat(
            runner
                .run(repo, Duration.ofSeconds(30), List.of("git", "branch", "--show-current"))
                .stdout()
                .strip())
        .isEqualTo("ABC-1");
  }

  @Test
  void leavesRepositoryOnItsOwnBranchAloneWhenAskedToReattach() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    runner.run(repo, Duration.ofSeconds(30), List.of("git", "checkout", "-q", "main"));

    String stopped = freeing.reattach(repo, "ABC-1");

    assertThat(stopped).isNull();
    assertThat(
            runner
                .run(repo, Duration.ofSeconds(30), List.of("git", "branch", "--show-current"))
                .stdout()
                .strip())
        .isEqualTo("main");
  }

  @Test
  void putsTheCheckoutBackWhenRecreatingTheBranchLeavesTheWorktreeUncut() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Path notDirectory = Files.writeString(dir.resolve("in-the-way"), "");

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, notDirectory.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RECREATE))
        .isInstanceOf(RuntimeException.class);

    assertThat(
            runner
                .run(repo, Duration.ofSeconds(30), List.of("git", "symbolic-ref", "-q", "HEAD"))
                .exitCode())
        .as("the repository is on a branch, not left detached")
        .isZero();
  }

  @Test
  void reattachesRepositoryDetachedAtTheBranchTipAndReportsNothingStopped() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    GitRepos.git(runner, repo, "switch", "-q", "--detach");

    String stopped = freeing.reattach(repo, "ABC-1");

    assertThat(stopped).isNull();
    assertThat(GitRepos.git(runner, repo, "branch", "--show-current").stdout().strip())
        .isEqualTo("ABC-1");
  }

  @Test
  void leavesDetachedRepositoryWhereItStandsWhenItIsNotAtTheBranchTip() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "task work");
    GitRepos.git(runner, repo, "commit", "-qam", "work");
    GitRepos.git(runner, repo, "switch", "-q", "--detach", "HEAD~1");

    String stopped = freeing.reattach(repo, "ABC-1");

    assertThat(stopped).isNull();
    assertThat(GitRepos.git(runner, repo, "branch", "--show-current").stdout().strip()).isEmpty();
  }
}
