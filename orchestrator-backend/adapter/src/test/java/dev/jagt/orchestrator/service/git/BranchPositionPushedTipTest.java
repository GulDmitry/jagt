package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BranchPositionPushedTipTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final BranchPosition branchPosition =
      new BranchPosition(GitServicesModel.commands(runner));

  @Test
  @Tag("scenario:git/a-pushed-tip-by-url-or-unread")
  void namesTheCommitTheRemoteHoldsWhenTheBranchWasPushedByUrl() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("f.txt"), "base");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");
    String url = GitRepos.git(runner, repo, "remote", "get-url", "origin").stdout().strip();
    GitRepos.git(runner, repo, "push", "-q", url, "ABC-42");
    String head = GitRepos.git(runner, repo, "rev-parse", "HEAD").stdout().strip();

    assertThat(branchPosition.pushedTip(repo, repo)).contains(head);
  }

  @Test
  @Tag("scenario:git/a-pushed-tip-by-url-or-unread")
  void leavesThePushedTipBlankWhenTheRemoteCannotBeListed() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("f.txt"), "base");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");
    GitRepos.git(runner, repo, "remote", "set-url", "origin", dir.resolve("gone.git").toString());

    assertThat(branchPosition.pushedTip(repo, repo)).isEmpty();
  }
}
