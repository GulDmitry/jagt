package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeDisposalUnregisteredTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final BranchQueries queries = new BranchQueries(commands);
  private final WorktreeDisposal disposal = GitServicesModel.disposal(commands, runner);
  private final RepositoryReads reads = GitServicesModel.reads(commands, runner);

  @Test
  void unregistersWorktreeWhoseDirectoryWasDeletedByHandAndDeletesItsBranch() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.addWorktree(runner, repo, dir.resolve("wt"), "ABC-1");
    runner.run(dir, GitRepos.TIMEOUT, List.of("rm", "-rf", dir.resolve("wt").toString()));

    disposal.removeWorktree(
        repo,
        dir.resolve("wt"),
        "ABC-1",
        new Teardown("api", "ABC-1", List.of(), Duration.ofMinutes(1)));

    assertThat(GitRepos.git(runner, repo, "worktree", "list").stdout()).doesNotContain("wt");
    assertThat(queries.branchExists(repo, "ABC-1")).isFalse();
  }

  @Test
  void discardsTheDiffCheckoutsOfRepositoryNobodyCanNameAnyMore() throws Exception {
    Path first = DiffCheckouts.diffWorktreePaths(FakeHost.machine(), "ABC-5", "gone").getFirst();
    Path last = DiffCheckouts.diffWorktreePaths(FakeHost.machine(), "ABC-5", "gone").getLast();
    Files.createDirectories(first);
    Files.writeString(first.resolve("f.txt"), "base");
    Files.createDirectories(last);
    Files.writeString(last.resolve("f.txt"), "task");

    disposal.discardDiffWorktrees("ABC-5", "gone");

    assertThat(first).doesNotExist();
    assertThat(last).doesNotExist();
  }

  @Test
  void namesTheCommonGitDirectoryOfRepository() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");

    Path common = reads.gitCommonDir(repo);

    assertThat(common).isEqualTo(repo.toRealPath().resolve(".git"));
  }
}
