package dev.jagt.orchestrator.service;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.Teardown;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.testing.FakeGitProcesses;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;

class RepoAttachLeftoverTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final WorktreeCreation worktreeCreation = mock(WorktreeCreation.class);
  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);

  @Test
  @Tag("scenario:platform/a-leftover-directory")
  void runsTeardownInLeftoverDirectoryBeforeTheCutOverIt() {
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    TestWorkspaceConfigBuilder workspace = new TestWorkspaceConfigBuilder(root);
    ConfigFile registryMain = workspace.registryOn("origin/main");
    when(config.load()).thenReturn(registryMain);
    state.putTask("ABC-7", workspace.attaching());
    TaskWorktreeGit worktreeGit =
        new TestTaskWorktreeGitBuilder(
                new FakeGitProcesses(),
                mock(RepositoryReads.class),
                worktreeCreation,
                worktreeDisposal)
            .build();
    RepoAttach attach =
        new TestRepoAttachBuilder(root, config, state, worktreeGit, mock(WorktreeSetup.class))
            .build();

    attach.attach("ABC-7", "registry", registryMain);

    InOrder order = inOrder(worktreeDisposal, worktreeCreation);
    order
        .verify(worktreeDisposal)
        .teardownLeftover(
            new Teardown("registry", "ABC-7", List.of(), Duration.ofMinutes(20)),
            root.resolve("data/tasks/ABC-7/worktrees/registry"));
    order
        .verify(worktreeCreation)
        .createWorktree(
            root.resolve("registry-repo"),
            root.resolve("data/tasks/ABC-7/worktrees/registry"),
            "ABC-7",
            "origin/main",
            BranchStrategy.FRESH);
  }
}
