package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChangedFilesCommitsAndPathsTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final SharedKnowledgeFiles agent = new SharedKnowledgeFiles();
  private final DiffReads diffReads = new DiffReads(commands, agent, new BoundedGit(runner));
  private final ChangedFiles changedFiles = new ChangedFiles(commands, agent, diffReads);

  @ParameterizedTest
  @ValueSource(strings = {"main", "origin/main"})
  void readsTheChangesSinceTheBaseCommittedAndNotNamingNewFilesButNotJagtsOwn(String baseBranch)
      throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("a.txt"), "base\n");
    Files.writeString(repo.resolve("b.txt"), "base\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(repo.resolve("a.txt"), "committed\n");
    GitRepos.git(runner, repo, "commit", "-qam", "ABC-42 Widen the column");
    Files.writeString(repo.resolve("b.txt"), "uncommitted\n");
    Files.writeString(repo.resolve("new.txt"), "fresh\n");
    Files.writeString(repo.resolve("task_context.md"), "the round brief");

    Changes changes = diffReads.changesSince(repo, repo, baseBranch, 100_000);

    assertThat(changes.patch()).contains("+committed", "+uncommitted");
    assertThat(changes.cut()).isFalse();
    assertThat(changes.untracked()).containsExactly("new.txt");
  }

  @Test
  void stopsReadingThePatchAtTheBoundAndCountsAllTheChangesAnyway() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("wide.txt"), "start\n");
    GitRepos.commit(runner, repo, "ABC-42 First file");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(repo.resolve("wide.txt"), "x".repeat(2_000) + "\n");
    Files.writeString(repo.resolve("extra.txt"), "added\n");
    GitRepos.git(runner, repo, "add", "extra.txt");
    GitRepos.git(runner, repo, "commit", "-qam", "ABC-42 Widen it");

    Changes changes = diffReads.changesSince(repo, repo, "main", 500);

    assertThat(changes.patch()).hasSize(500);
    assertThat(changes.cut()).isTrue();
    assertThat(changes.totals()).isEqualTo(new Totals(2, 2, 1));
  }

  @Test
  void namesNoNewFileWhoseNameTheBoundCut() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("kept.txt"), "start\n");
    GitRepos.commit(runner, repo, "ABC-42 Start");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(repo.resolve("one.txt"), "1\n");
    Files.writeString(repo.resolve("two.txt"), "2\n");

    Changes changes = diffReads.changesSince(repo, repo, "main", 10);

    assertThat(changes.untracked()).containsExactly("one.txt");
  }

  @Test
  void listsTheCommitsAndFilesTheTaskAddedSinceTheBase() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("a.txt"), "base\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(repo.resolve("a.txt"), "committed\n");
    GitRepos.git(runner, repo, "commit", "-qam", "ABC-42 Widen the column");

    assertThat(diffReads.commitsSince(repo, repo, "main"))
        .contains("ABC-42 Widen the column")
        .doesNotContain("init");
    assertThat(diffReads.statSince(repo, repo, "main")).contains("a.txt");
  }

  @Test
  void namesEveryChangedPathCommittedUncommittedNewAndBothSidesOfRenameButNotJagtsOwn()
      throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.createDirectories(repo.resolve("auth"));
    Files.writeString(repo.resolve("auth/Login.java"), "class Login {}\n");
    Files.writeString(repo.resolve("b.txt"), "base\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    GitRepos.git(runner, repo, "mv", "auth/Login.java", "Login.java");
    GitRepos.git(runner, repo, "commit", "-qm", "ABC-42 Move the login");
    Files.writeString(repo.resolve("b.txt"), "uncommitted\n");
    Files.writeString(repo.resolve("new ü.txt"), "fresh\n");
    Files.writeString(repo.resolve("task_context.md"), "the round brief");

    List<String> paths = changedFiles.changedPaths(repo, repo, "main");

    assertThat(paths)
        .containsExactlyInAnyOrder("auth/Login.java", "Login.java", "b.txt", "new ü.txt");
  }
}
