package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BranchPositionPublishingTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final BranchPosition branchPosition = new BranchPosition(commands);

  @Test
  void readsBranchAsAheadOfItsTargetOnlyOnceItCarriesCommitTheTargetLacks() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");

    assertThat(branchPosition.aheadOfTarget(repo, repo, "main")).isFalse();

    Files.writeString(repo.resolve("f.txt"), "changed");
    GitRepos.commit(runner, repo, "ABC-42 Widen the column");

    assertThat(branchPosition.aheadOfTarget(repo, repo, "main")).isTrue();
  }

  @Test
  void readsBranchAsUnpublishedUntilItsRemoteBranchHoldsItsHead() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("f.txt"), "base");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");

    assertThat(branchPosition.unpublished(repo, repo)).isTrue();

    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-42");

    assertThat(branchPosition.unpublished(repo, repo)).isFalse();

    Files.writeString(repo.resolve("f.txt"), "changed");
    GitRepos.git(runner, repo, "commit", "-qam", "ABC-42 Widen the column");

    assertThat(branchPosition.unpublished(repo, repo)).isTrue();
  }

  @Test
  void namesTheCommitTheRemoteBranchHoldsOnceThePushLanded() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("f.txt"), "base");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");

    assertThat(branchPosition.pushedTip(repo, repo)).isEmpty();

    GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-42");
    String head = GitRepos.git(runner, repo, "rev-parse", "HEAD").stdout().strip();

    assertThat(branchPosition.pushedTip(repo, repo)).contains(head);
  }

  @Test
  void readsOneBranchNamePerLineIgnoringBlanks() {
    assertThat(TreeChanges.branchNames("ABC-40\nABC-41\n\n  main  \n"))
        .containsExactly("ABC-40", "ABC-41", "main");
    assertThat(TreeChanges.branchNames("")).isEmpty();
  }

  @Test
  void readsWorktreeAheadOfItsTargetAndNeverUnpublishedWhereTheRepositoryHasNoRemote()
      throws Exception {
    Path repo = dir.resolve("repo");
    Files.createDirectories(repo);
    GitRepos.git(runner, dir, "init", "-q", "-b", "main", repo.toString());
    Files.writeString(repo.resolve("A.java"), "class A {}");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "branch", "dev");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-1");
    Files.writeString(repo.resolve("B.java"), "class B {}");
    GitRepos.commit(runner, repo, "task");
    BranchPosition branchPosition =
        new BranchPosition(
            new GitCommands(
                runner,
                _ -> java.util.Optional.of(dev.jagt.orchestrator.task.repo.Remote.LOCAL),
                new TransportReach(new ReachLedger(), runner)));

    assertThat(branchPosition.aheadOfTarget(repo, repo, "dev")).isTrue();
    assertThat(branchPosition.unpublished(repo, repo)).isFalse();
  }
}
