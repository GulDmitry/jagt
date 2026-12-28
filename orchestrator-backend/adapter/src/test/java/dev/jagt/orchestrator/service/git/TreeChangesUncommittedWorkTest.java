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

class TreeChangesUncommittedWorkTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final SharedKnowledgeFiles agent = new SharedKnowledgeFiles();
  private final TreeChanges treeChanges = new TreeChanges(commands, agent);

  @Test
  void readsTheWorkWorktreeHoldsUncommittedAndIgnoresJagtsOwnFiles() throws Exception {
    Path repo = dir.resolve("repo");
    Files.createDirectories(repo);
    GitRepos.git(runner, dir, "init", "-q", "-b", "main", repo.toString());
    Files.writeString(repo.resolve("a file.java"), "class A {}");
    GitRepos.commit(runner, repo, "init");

    Files.writeString(repo.resolve("task_context.md"), "the round brief");
    assertThat(treeChanges.hasUncommittedChanges(repo, repo)).isFalse();

    Files.writeString(repo.resolve("a file.java"), "class A { int x; }");
    assertThat(treeChanges.hasUncommittedChanges(repo, repo)).isTrue();
  }

  @Test
  void readsAnEditedTrackedFileAsTrackedChangeButAnUntrackedFileAsNone() throws Exception {
    Path repo = dir.resolve("repo");
    Files.createDirectories(repo);
    GitRepos.git(runner, dir, "init", "-q", "-b", "main", repo.toString());
    Files.writeString(repo.resolve("A.java"), "class A {}");
    GitRepos.commit(runner, repo, "init");

    Files.writeString(repo.resolve("notes.md"), "a draft");
    assertThat(treeChanges.hasTrackedChanges(repo, repo)).isFalse();

    Files.writeString(repo.resolve("A.java"), "class A { int x; }");
    assertThat(treeChanges.hasTrackedChanges(repo, repo)).isTrue();
  }

  @Test
  void readsTheTreeAsChangedByAnEditToItsWorkButNotByJagtsOwnFiles() throws Exception {
    Path repo = dir.resolve("repo");
    Files.createDirectories(repo);
    GitRepos.git(runner, dir, "init", "-q", "-b", "main", repo.toString());
    Files.writeString(repo.resolve("A.java"), "class A {}");
    GitRepos.commit(runner, repo, "init");
    Files.writeString(repo.resolve("A.java"), "class A { int x; }");
    String answered = treeChanges.treeState(repo, repo);

    Files.writeString(repo.resolve("task_context.md"), "the next brief");
    assertThat(treeChanges.treeState(repo, repo)).isEqualTo(answered);

    Files.writeString(repo.resolve("A.java"), "class A { int y; }");
    assertThat(treeChanges.treeState(repo, repo)).isNotEqualTo(answered);
  }

  @Test
  void readsTheTreeWithoutRunningDiffProgramTheSessionSet() throws Exception {
    Path repo = dir.resolve("repo");
    Files.createDirectories(repo);
    GitRepos.git(runner, dir, "init", "-q", "-b", "main", repo.toString());
    Files.writeString(repo.resolve("A.java"), "class A {}");
    GitRepos.commit(runner, repo, "init");
    Path ran = dir.resolve("ran");
    Path program = dir.resolve("external.sh");
    Files.writeString(program, "#!/bin/sh\ntouch " + ran + "\n");
    program.toFile().setExecutable(true);
    GitRepos.git(runner, repo, "config", "diff.external", program.toString());
    Files.writeString(repo.resolve("A.java"), "class A { int x; }");

    treeChanges.treeState(repo, repo);

    assertThat(ran).doesNotExist();
  }

  @Test
  void readsFileRenamedIntoJagtsOwnFileAsNoUncommittedWork() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("brief.md"), "the round brief");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "mv", "brief.md", "task_context.md");

    assertThat(treeChanges.hasUncommittedChanges(repo, repo)).isFalse();
  }
}
