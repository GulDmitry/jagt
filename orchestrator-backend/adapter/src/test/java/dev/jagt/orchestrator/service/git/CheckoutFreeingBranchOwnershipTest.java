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
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckoutFreeingBranchOwnershipTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);
  private final BranchQueries queries = new BranchQueries(commands);
  private final CheckoutFreeing freeing = new CheckoutFreeing(commands, queries);

  @Test
  void findsTheWorktreeSomeoneElseCutOnTheTaskBranch() throws Exception {
    Path repo = GitRepos.emptyRepo(runner, dir);
    GitRepos.addWorktree(runner, repo, dir.resolve("by-hand"), "ABC-1");

    Optional<Path> found = queries.worktreeOf(repo, "ABC-1");

    assertThat(found).contains(dir.resolve("by-hand").toRealPath());
  }

  @Test
  void findsNoWorktreeWhereOnlyTheRepositoryItselfHasTheBranchCheckedOut() throws Exception {
    Path repo = dir.resolve("repo");
    GitRepos.git(runner, dir, "init", "-q", "-b", "ABC-1", repo.toString());
    GitRepos.git(runner, repo, "commit", "-q", "--allow-empty", "-m", "init");

    Optional<Path> found = queries.worktreeOf(repo.toRealPath(), "ABC-1");

    assertThat(found).isEmpty();
  }

  @Test
  void refusesWhenAnotherWorktreeHoldsTheBranch() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    runner.run(repo, Duration.ofSeconds(30), List.of("git", "checkout", "-q", "main"));
    runner.run(
        repo,
        Duration.ofSeconds(30),
        List.of("git", "worktree", "add", "-q", dir.resolve("elsewhere").toString(), "ABC-1"));

    assertThatThrownBy(() ->
            creation.createWorktree(
                repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("elsewhere")
        .hasMessageContaining("free it there");
    assertThat(dir.resolve("wt")).doesNotExist();
  }

  @Test
  void reportsWhyTheBranchCouldNotBePutBackWhenAnotherWorktreeNowHoldsIt() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    GitRepos.git(runner, repo, "switch", "-q", "--detach");
    GitRepos.git(
        runner, repo, "worktree", "add", "-q", dir.resolve("elsewhere").toString(), "ABC-1");

    String stopped = freeing.reattach(repo, "ABC-1");

    assertThat(stopped).contains("ABC-1").contains("elsewhere");
  }

  @Test
  void recreatesTheBranchWhenTheWorktreeHoldingItWasDeletedByHand() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "branch", "ABC-1");
    GitRepos.git(runner, repo, "worktree", "add", "-q", dir.resolve("gone").toString(), "ABC-1");
    runner.run(dir, GitRepos.TIMEOUT, List.of("rm", "-rf", dir.resolve("gone").toString()));

    creation.createWorktree(
        repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RECREATE);

    assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("base");
    assertThat(GitRepos.git(runner, repo, "worktree", "list").stdout()).doesNotContain("gone");
  }

  @Test
  void readsWorktreeAsStandingOnBranchOnlyOnceItsHeadHoldsWhatOriginHasThere() throws Exception {
    final Path repo = GitRepos.clone(runner, dir, "repo", "base");
    final Path other =
        GitScenariosModel.siblingClone(runner, dir, GitRepos.originOf(dir, "repo"), "other");
    GitRepos.git(runner, other, "checkout", "-qb", "ABC-41");
    Files.writeString(other.resolve("g.txt"), "stacked on");
    GitRepos.commit(runner, other, "ABC-41");
    GitRepos.git(runner, other, "push", "-q", "origin", "ABC-41");

    assertThat(queries.standsOn(repo, "ABC-41")).isFalse();

    GitRepos.git(runner, repo, "reset", "-q", "--hard", "origin/ABC-41");

    assertThat(queries.standsOn(repo, "ABC-41")).isTrue();
  }

  @Test
  void stillFindsTheWorktreeSomeoneElseCutOnTheTaskBranchAfterDeletingItsDirectoryByHand()
      throws Exception {
    Path repo = GitRepos.emptyRepo(runner, dir);
    GitRepos.addWorktree(runner, repo, dir.resolve("by-hand"), "ABC-1");
    Path where = dir.toRealPath().resolve("by-hand");
    Files.delete(where.resolve(".git"));
    Files.delete(where);

    Optional<Path> found = queries.worktreeOf(repo, "ABC-1");

    assertThat(found).contains(where);
  }
}
