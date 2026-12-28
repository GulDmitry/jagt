package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeCreationCutFromOriginTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);
  private final RepositoryReads reads = GitServicesModel.reads(commands, runner);

  @Test
  void cutsTheWorktreeFromFreshlyFetchedUpstreamEvenWhenBaseBranchIsSpelledLocally()
      throws Exception {
    final Path repo = GitRepos.clone(runner, dir, "repo", "base");
    Path other =
        GitScenariosModel.siblingClone(runner, dir, GitRepos.originOf(dir, "repo"), "other");
    Files.writeString(other.resolve("f.txt"), "moved on");
    GitRepos.git(runner, other, "commit", "-qam", "ahead");
    GitRepos.git(runner, other, "push", "-q", "origin", "main");

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "main", BranchStrategy.FRESH);

    assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("moved on");
  }

  @Test
  void startsBranchFreshFromBaseWhenReopenedTicketRecreatesIt() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("f.txt"), "stale merged work");
    GitRepos.git(runner, repo, "commit", "-qam", "old");
    GitRepos.git(runner, repo, "checkout", "-q", "main");

    creation.createWorktree(
        repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RECREATE);

    assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("base");
  }

  @Test
  void leavesTheTaskBranchWithoutTheBaseBranchAsUpstream() throws Exception {
    Path origin = dir.resolve("origin.git");
    Path repo = dir.resolve("repo");
    GitRepos.git(runner, dir, "init", "-q", "--bare", "-b", "release", origin.toString());
    GitRepos.git(runner, dir, "clone", "-q", origin.toString(), repo.toString());
    Files.writeString(repo.resolve("f.txt"), "base");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "release");

    creation.createWorktree(
        repo, dir.resolve("wt"), "ABC-1", "origin/release", BranchStrategy.FRESH);

    var upstream =
        GitRepos.git(runner, dir.resolve("wt"), "rev-parse", "--abbrev-ref", "ABC-1@{upstream}");
    assertThat(upstream.exitCode()).isNotZero();
  }

  @Test
  void clearsStaleLeftoverDirectoryBeforeCreatingTheWorktree() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    Path wt = dir.resolve("wt");
    Files.createDirectories(wt);
    Files.writeString(wt.resolve("leftover.txt"), "stale");

    creation.createWorktree(repo, wt, "ABC-1", "origin/main", BranchStrategy.FRESH);

    assertThat(wt.resolve("f.txt")).hasContent("base");
  }

  @Test
  void readsTheRemoteWithoutTheTokenItsUrlCarries() throws Exception {
    GitRepos.git(runner, dir, "init", "-q", dir.toString());
    GitRepos.git(runner, dir, "remote", "add", "origin", "https://bot:s3cret@code.example/g/p.git");

    String remote = reads.remoteUrl(dir);

    assertThat(remote).isEqualTo("https://code.example/g/p.git");
  }

  @Test
  void cutsTaskWorktreeFromTheLocalBaseBranchWhereTheRepositoryHasNoRemote() throws Exception {
    Path repo = dir.resolve("repo");
    GitRepos.git(runner, dir, "init", "-q", "-b", "main", repo.toString());
    Files.writeString(repo.resolve("f.txt"), "base");
    GitRepos.commit(runner, repo, "init");
    WorktreeCreation creation =
        GitServicesModel.creation(
            new GitCommands(
                runner,
                _ -> Optional.of(dev.jagt.orchestrator.task.repo.Remote.LOCAL),
                new TransportReach(new ReachLedger(), runner)),
            runner);

    creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "main", BranchStrategy.FRESH);

    assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("base");
  }

  @Test
  void cutsTaskWorktreeFromTheRemoteTheProjectNamesInsteadOfOrigin() throws Exception {
    Path upstream = dir.resolve("upstream.git");
    Path repo = dir.resolve("repo");
    GitRepos.git(runner, dir, "init", "-q", "--bare", "-b", "main", upstream.toString());
    GitRepos.git(
        runner, dir, "clone", "-q", "-o", "upstream", upstream.toString(), repo.toString());
    Files.writeString(repo.resolve("f.txt"), "base");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "upstream", "main");
    WorktreeCreation creation =
        GitServicesModel.creation(
            new GitCommands(
                runner,
                _ -> Optional.of(new dev.jagt.orchestrator.task.repo.Remote("upstream")),
                new TransportReach(new ReachLedger(), runner)),
            runner);

    creation.createWorktree(
        repo, dir.resolve("wt"), "ABC-1", "upstream/main", BranchStrategy.FRESH);

    assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("base");
  }
}
