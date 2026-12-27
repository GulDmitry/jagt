package dev.jagt.orchestrator.service.git;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.TestProjectConfigBuilder;
import dev.jagt.orchestrator.service.task.ArchivedTaskFolder;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Setup.Dependencies;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;

class WorktreeOrphansTeardownTest {

  @TempDir private Path root;
  private final GitCommands git = mock(GitCommands.class);
  private final Processes processes = mock(Processes.class);
  private Path repo;
  private WorktreeOrphans orphans;

  @BeforeEach
  void setUp() throws IOException {
    repo = Files.createDirectories(root.resolve("demo-repo"));
    TestOrphanScanBuilder demo = new TestOrphanScanBuilder(root);
    ProjectConfig project =
        TestProjectConfigBuilder.projectConfig()
            .withPath(repo.toString())
            .withSetup(
                new ProjectConfig.Setup(
                    List.of(),
                    null,
                    List.of(),
                    List.of(),
                    null,
                    Dependencies.NONE,
                    List.of("down", "{branch}"),
                    null))
            .build();
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(demo.config().withProjects(Map.of("demo", project)));
    var state = stateService().withRoot(root).build();
    orphans =
        new WorktreeOrphans(
            config,
            git,
            new OrphanScan(config, state, demo.paths()),
            new OrphanEnding(
                new WorktreeTeardown(new WorktreeCommand(processes)),
                new OrphanFolders(state, demo.paths().layout(), mock(ArchivedTaskFolder.class))));
    when(processes.run(any(), any(), anyList())).thenReturn(new Processes.Result(0, "", ""));
  }

  @Test
  @Tag("scenario:platform/an-orphan-that-is-deleted")
  void runsTheTeardownBeforeGitRemovesRegisteredOrphan() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-48-demo"));
    Files.writeString(orphan.resolve(".git"), "gitdir: " + repo + "/.git/worktrees/x");
    List<String> remove = List.of("git", "worktree", "remove", "--force", orphan.toString());
    when(git.run(repo, List.of("git", "worktree", "list", "--porcelain")))
        .thenReturn(
            new Processes.Result(0, "worktree " + repo + "\n\nworktree " + orphan + "\n", ""));
    when(git.run(repo, remove)).thenReturn(new Processes.Result(0, "", ""));

    orphans.delete("ABC-48-demo");

    InOrder order = inOrder(processes, git);
    order.verify(processes).run(orphan, Duration.ofMinutes(20), List.of("down", "ABC-48"));
    order.verify(git).run(repo, remove);
  }

  @Test
  @Tag("scenario:platform/an-orphan-that-is-deleted")
  void runsTheTeardownBeforeAnUnregisteredOrphanDirectoryIsDeleted() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("tasks/ABC-52/worktrees/demo"));
    when(git.run(repo, List.of("git", "worktree", "list", "--porcelain")))
        .thenReturn(new Processes.Result(0, "worktree " + repo + "\n", ""));

    orphans.delete("ABC-52/demo");

    verify(processes).run(orphan, Duration.ofMinutes(20), List.of("down", "ABC-52"));
    assertThat(orphan).doesNotExist();
  }

  @Test
  void runsNoTeardownForDeployWorktreeOrphan() throws IOException {
    when(git.run(repo, List.of("git", "worktree", "list", "--porcelain")))
        .thenReturn(new Processes.Result(0, "worktree " + repo + "\n", ""));
    Path orphan = Files.createDirectories(root.resolve("tasks/ABC-55/worktrees/demo-deploy"));

    orphans.delete("ABC-55/demo-deploy");

    verifyNoInteractions(processes);
    assertThat(orphan).doesNotExist();
  }
}
