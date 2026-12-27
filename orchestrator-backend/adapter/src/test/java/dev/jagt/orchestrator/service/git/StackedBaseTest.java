package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StackedBaseTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final StackedBase stackedBase = new StackedBase(GitServicesModel.commands(runner));

  @Test
  void namesTheBranchWhoseCommitsHeadHoldsWhenTheTargetLacksThem() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.PushedBranches.pushBranchWithCommit(runner, repo, "ABC-41", "g.txt", "parent work");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");
    Files.writeString(repo.resolve("h.txt"), "own work");
    GitRepos.commit(runner, repo, "own work");

    Optional<String> base = stackedBase.unrecordedBase(repo, repo, "main", "ABC-42");

    assertThat(base).contains("ABC-41");
  }

  @Test
  void namesTheBranchWhoseCommitsHeadHoldsOnlyAsCopiesUnderNewShas() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.PushedBranches.pushBranchWithCommit(runner, repo, "ABC-41", "g.txt", "parent work");
    GitRepos.git(runner, repo, "checkout", "-q", "main");
    Files.writeString(repo.resolve("m.txt"), "later on main");
    GitRepos.commit(runner, repo, "later on main");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");
    GitRepos.git(runner, repo, "cherry-pick", "origin/ABC-41");

    Optional<String> base = stackedBase.unrecordedBase(repo, repo, "main", "ABC-42");

    assertThat(base).contains("ABC-41");
  }

  @Test
  void namesNoBranchWhenHeadHoldsOnlyTheTargetsCommitsAndItsOwn() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.PushedBranches.pushBranchWithCommit(runner, repo, "ABC-41", "g.txt", "parent work");
    GitRepos.git(runner, repo, "checkout", "-q", "main");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");
    Files.writeString(repo.resolve("h.txt"), "own work");
    GitRepos.commit(runner, repo, "own work");
    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-42");

    Optional<String> base = stackedBase.unrecordedBase(repo, repo, "main", "ABC-42");

    assertThat(base).isEmpty();
  }

  @Test
  void namesNoBranchWhenTheRecordedBaseIsTheTarget() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.PushedBranches.pushBranchWithCommit(runner, repo, "ABC-41", "g.txt", "parent work");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");

    Optional<String> base = stackedBase.unrecordedBase(repo, repo, "ABC-41", "ABC-42");

    assertThat(base).isEmpty();
  }
}
