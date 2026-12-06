package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.StubAgentProperties;
import dev.jagt.orchestrator.adapter.agent.StubAgentRuntime;
import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DiffReadsOwnDiffTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner();
  private final GitCommands commands = GitRepos.commands(runner);
  private final StubAgentRuntime agent = new StubAgentRuntime(StubAgentProperties.defaults());
  private final DiffReads diffReads = new DiffReads(commands, agent);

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
}
