package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommitReadsTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final CommitReads reads =
      new CommitReads(
          commands, new DiffReads(commands, new SharedKnowledgeFiles(), new BoundedGit(runner)));

  @Test
  void readsOnlyTheChangesMadeAfterTheCommitWhereItIsStillAnAncestorOfHead() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("first.txt"), "one\n");
    GitRepos.git(runner, repo, "add", ".");
    GitRepos.git(runner, repo, "commit", "-qm", "first");
    String judged = reads.head(repo, repo);
    Files.writeString(repo.resolve("first.txt"), "two\n");
    GitRepos.git(runner, repo, "commit", "-qam", "second");

    var since = reads.changesSince(repo, repo, judged, DiffReads.MAX_READ);

    assertThat(since.orElseThrow().patch()).contains("+two").doesNotContain("+one");
  }

  @Test
  void readsNothingWhereTheCommitLeftTheHistoryOfHead() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("first.txt"), "one\n");
    GitRepos.git(runner, repo, "add", ".");
    GitRepos.git(runner, repo, "commit", "-qm", "first");
    String before = reads.head(repo, repo);
    GitRepos.git(runner, repo, "commit", "-q", "--amend", "-m", "rewritten");

    var since = reads.changesSince(repo, repo, before, DiffReads.MAX_READ);

    assertThat(since).isEmpty();
  }
}
