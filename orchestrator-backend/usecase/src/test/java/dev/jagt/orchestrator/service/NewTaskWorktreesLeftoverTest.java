package dev.jagt.orchestrator.service;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.Teardown;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.testing.FakeGitProcesses;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;

class NewTaskWorktreesLeftoverTest {

  @TempDir private Path root;

  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);
  private final WorktreeCreation worktreeCreation = mock(WorktreeCreation.class);
  private final ConfigService config = mock(ConfigService.class);
  private NewTaskWorktrees worktrees;

  @BeforeEach
  void setUp() {
    TaskWorktreeGit worktreeGit =
        new TestTaskWorktreeGitBuilder(
                new FakeGitProcesses(),
                mock(RepositoryReads.class),
                worktreeCreation,
                worktreeDisposal)
            .build();
    worktrees =
        new TestNewTaskWorktreesBuilder(
                root,
                config,
                TestStateServiceBuilder.stateService().withRoot(root).build(),
                worktreeGit,
                mock(WorktreeSetup.class))
            .worktrees();
  }

  @Test
  @Tag("scenario:platform/a-leftover-directory")
  void runsTeardownInLeftoverDirectoryBeforeTheCutOverIt() {
    Path leftover = root.resolve("data/tasks/ABC-9/worktrees/proj");

    worktrees.cut(
        NewTask.builder("ABC-9", "proj").build(),
        new TestWorkspaceConfigBuilder(root).oneProject(),
        BranchStrategy.FRESH);

    InOrder order = inOrder(worktreeDisposal, worktreeCreation);
    order
        .verify(worktreeDisposal)
        .teardownLeftover(
            new Teardown("proj", "ABC-9", List.of(), Duration.ofMinutes(20)), leftover);
    order
        .verify(worktreeCreation)
        .createWorktree(
            root.resolve("repo"), leftover, "ABC-9", "origin/main", BranchStrategy.FRESH);
  }

  @Test
  @Tag("scenario:platform/a-leftover-directory")
  void runsTeardownInLeftoverDirectoryBeforeThePlacementCutsOverIt() {
    ConfigFile apiWebDev = new TestWorkspaceConfigBuilder(root).apiWebDev();
    when(config.load()).thenReturn(apiWebDev);
    Path leftover = root.resolve("data/tasks/ABC-9/worktrees/api");

    worktrees.place(NewTask.builder("ABC-9", "api").build(), apiWebDev, _ -> {});

    InOrder order = inOrder(worktreeDisposal, worktreeCreation);
    order
        .verify(worktreeDisposal)
        .teardownLeftover(
            new Teardown("api", "ABC-9", List.of(), Duration.ofMinutes(20)), leftover);
    order
        .verify(worktreeCreation)
        .createWorktree(Path.of("/api"), leftover, "ABC-9", "origin/main", BranchStrategy.FRESH);
  }
}
