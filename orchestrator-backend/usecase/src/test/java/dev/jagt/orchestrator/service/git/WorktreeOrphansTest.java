package dev.jagt.orchestrator.service.git;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.ArchivedTaskFolder;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeOrphansTest {

  @TempDir private Path root;
  private final ConfigService config = mock(ConfigService.class);
  private final GitCommands git = mock(GitCommands.class);
  private final ArchivedTaskFolder folders = mock(ArchivedTaskFolder.class);
  private Path repo;
  private Path registered;
  private StateService state;
  private WorktreeOrphans orphans;

  @BeforeEach
  void setUp() throws IOException {
    repo = Files.createDirectories(root.resolve("demo-repo"));
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withData(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    state = stateService().withRoot(root).build();
    OrphanScan scan = new OrphanScan(config, state, paths);
    orphans = new WorktreeOrphans(config, git, scan, new OrphanFolders(state, paths, folders));
    registered = root.resolve("ABC-48-demo");
    when(git.run(repo, List.of("git", "worktree", "list", "--porcelain")))
        .thenReturn(
            new Processes.Result(0, "worktree " + repo + "\n\nworktree " + registered + "\n", ""));
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "demo",
                        new ProjectConfig(repo.toString(), "origin/main", "dev", List.of())))
                .withWorktree(
                    ConfigFile.WorktreeConfig.defaults().withCopyGlobs(List.of("**/.env"))));
  }

  @Test
  void shelvesTheTaskFolderOfFinishedTaskOnceItsLeftWorktreeIsDeleted() throws IOException {
    Files.createDirectories(root.resolve("tasks/ABC-52/worktrees/demo"));
    Path other = Files.createDirectories(root.resolve("tasks/ABC-99/worktrees/demo"));
    state.putTask(
        "ABC-99", TaskState.builder("demo", other.toString(), TaskStatus.IN_PROGRESS).build());
    when(git.run(repo, List.of("git", "worktree", "list", "--porcelain")))
        .thenReturn(new Processes.Result(0, "worktree " + repo + "\n", ""));

    orphans.delete("ABC-52/demo");

    verify(folders).shelve("ABC-52", null);
  }

  @Test
  void shelvesTheTaskFolderOfFinishedTaskOnceItsRegisteredWorktreeIsRemoved() throws IOException {
    Path left = Files.createDirectories(root.resolve("tasks/ABC-54/worktrees/demo"));
    when(git.run(repo, List.of("git", "worktree", "list", "--porcelain")))
        .thenReturn(
            new Processes.Result(0, "worktree " + repo + "\n\nworktree " + left + "\n", ""));
    when(git.run(repo, List.of("git", "worktree", "remove", "--force", left.toString())))
        .thenReturn(new Processes.Result(0, "", ""));

    orphans.delete("ABC-54/demo");

    verify(folders).shelve("ABC-54", null);
  }

  @Test
  void keepsTheTaskFolderOfLiveTaskWhenAnotherOfItsWorktreesIsDeleted() throws IOException {
    Path live = Files.createDirectories(root.resolve("tasks/ABC-53/worktrees/api"));
    Files.createDirectories(root.resolve("tasks/ABC-53/worktrees/demo"));
    state.putTask(
        "ABC-53", TaskState.builder("api", live.toString(), TaskStatus.IN_PROGRESS).build());
    when(git.run(repo, List.of("git", "worktree", "list", "--porcelain")))
        .thenReturn(new Processes.Result(0, "worktree " + repo + "\n", ""));

    orphans.delete("ABC-53/demo");

    verify(folders, never()).shelve(any(), any());
  }

  @Test
  void deletesTheOrphanItIsNamedForEvenWhereItHoldsCopiedSecret() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-48-demo"));
    Files.writeString(orphan.resolve(".env"), "TOKEN=secret");

    when(git.run(repo, List.of("git", "worktree", "list", "--porcelain")))
        .thenReturn(new Processes.Result(0, "worktree " + repo + "\n", ""));

    String said = orphans.delete("ABC-48-demo");

    assertThat(orphan).doesNotExist();
    assertThat(said).isEqualTo("deleted " + orphan);
  }

  @Test
  void refusesToDeleteDirectoryThatIsNoOrphan() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-48-demo"));
    Files.writeString(orphan.resolve(".env"), "TOKEN=secret");

    assertThatThrownBy(() -> orphans.delete("demo-repo"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(repo).exists();
    assertThat(orphan).exists();
  }

  @Test
  void saysWhyAnOrphanCouldNotBeDeletedAndKeepsIt() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-48-demo"));
    Files.writeString(orphan.resolve(".env"), "TOKEN=secret");

    Files.createDirectories(orphan.resolve("sub"));
    Files.writeString(orphan.resolve("sub").resolve("a.txt"), "work");
    Files.setPosixFilePermissions(
        orphan.resolve("sub"), PosixFilePermissions.fromString("r-xr-xr-x"));

    when(git.run(repo, List.of("git", "worktree", "list", "--porcelain")))
        .thenReturn(new Processes.Result(0, "worktree " + repo + "\n", ""));

    String said = orphans.delete("ABC-48-demo");

    assertThat(said).startsWith("could not delete " + orphan + ": ");
    assertThat(orphan.resolve("sub").resolve("a.txt")).exists();
  }

  @Test
  void removesRegisteredOrphanThroughGitInItsRepositoryAndNothingElse() throws IOException {
    Path orphan = Files.createDirectories(registered);
    Files.writeString(orphan.resolve(".git"), "gitdir: " + repo + "/.git/worktrees/x");
    when(git.run(repo, List.of("git", "worktree", "remove", "--force", orphan.toString())))
        .thenReturn(new Processes.Result(0, "", ""));

    String said = orphans.delete("ABC-48-demo");

    assertThat(said).isEqualTo("deleted " + orphan);
    verify(git).run(repo, List.of("git", "worktree", "remove", "--force", orphan.toString()));
    verify(git, never()).run(repo, List.of("git", "worktree", "prune"));
  }

  @Test
  void keepsRegisteredOrphanAndSaysWhyWhereGitCannotRemoveIt() throws IOException {
    Path orphan = Files.createDirectories(registered);
    Files.writeString(orphan.resolve(".git"), "gitdir: " + repo + "/.git/worktrees/x");
    when(git.run(repo, List.of("git", "worktree", "remove", "--force", orphan.toString())))
        .thenReturn(new Processes.Result(128, "", "fatal: locked\n"));

    String said = orphans.delete("ABC-48-demo");

    assertThat(said).isEqualTo("could not remove " + orphan + ": fatal: locked");
    assertThat(orphan).exists();
  }
}
