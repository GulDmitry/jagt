package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DiffReadsOwnDiffTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final SharedKnowledgeFiles agent = new SharedKnowledgeFiles();
  private final DiffReads diffReads = new DiffReads(commands, agent, new BoundedGit(runner));

  @Test
  void identifiesTheTasksOwnDiffTheSameAfterTheBaseMovedUnderItAndDifferentOnceItsWorkChanges()
      throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("a.txt"), "1\n2\n3\n4\n5\n6\n7\n8\n");
    GitRepos.git(runner, repo, "add", ".");
    GitRepos.git(runner, repo, "commit", "-qam", "c");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "work");
    Files.writeString(repo.resolve("a.txt"), "1\n2\n3\n4\n5\n6\n7 changed\n8\n");
    GitRepos.git(runner, repo, "commit", "-qam", "c");
    final String before = diffReads.ownDiffId(repo, repo, "main").orElseThrow();

    GitRepos.git(runner, repo, "checkout", "-q", "main");
    Files.writeString(repo.resolve("a.txt"), "0\n1\n2\n3\n4\n5\n6\n7\n8\n");
    Files.writeString(repo.resolve("other.txt"), "elsewhere\n");
    GitRepos.git(runner, repo, "add", ".");
    GitRepos.git(runner, repo, "commit", "-qam", "c");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    GitRepos.git(runner, repo, "checkout", "-q", "work");
    GitRepos.git(runner, repo, "rebase", "-q", "main");
    String afterBaseMoved = diffReads.ownDiffId(repo, repo, "main").orElseThrow();

    Files.writeString(repo.resolve("a.txt"), "0\n1\n2\n3\n4\n5\n6\n7 changed again\n8\n");
    String afterOwnChange = diffReads.ownDiffId(repo, repo, "main").orElseThrow();

    assertThat(afterBaseMoved).isEqualTo(before);
    assertThat(afterOwnChange).isNotEqualTo(before);
  }

  @Test
  void cannotIdentifyAnOwnDiffWhileNewFileIsUntracked() throws Exception {
    Path repo = dir.resolve("repo");
    Files.createDirectories(repo);
    GitRepos.git(runner, dir, "init", "-q", "-b", "main", repo.toString());
    Files.writeString(repo.resolve("A.java"), "class A {}");
    GitRepos.commit(runner, repo, "init");
    Files.writeString(repo.resolve("New.java"), "class New {}");

    assertThat(diffReads.ownDiffId(repo, repo, "main")).isEmpty();
  }

  @Test
  void identifiesTheOwnDiffWhileOnlyJagtsOwnFilesAreUntracked() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("a.txt"), "1\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(repo.resolve("task_context.md"), "the round brief");

    assertThat(diffReads.ownDiffId(repo, repo, "main")).isPresent();
  }

  @Test
  void readsOnlyUpToTheBoundAndStillGivesStableIdWhenOwnDiffIsPastIt() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("a.txt"), "1\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(
        repo.resolve("a.txt"), "a line of forty characters, give or take\n".repeat(4000));
    Processes spied = spy(new ProcessRunner(new ChildProcesses()));
    DiffReads bounded =
        new DiffReads(
            GitServicesModel.commands(spied), new SharedKnowledgeFiles(), new BoundedGit(spied));
    String first = bounded.ownDiffId(repo, repo, "main").orElseThrow();
    String second = bounded.ownDiffId(repo, repo, "main").orElseThrow();

    assertThat(second).isEqualTo(first);
    verify(spied, atLeastOnce())
        .runBounded(eq(repo), any(), eq(DiffReads.MAX_READ), argThat(cmd -> cmd.contains("-U0")));
  }
}
