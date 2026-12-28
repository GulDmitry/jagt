package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NewTaskWorktreesTeardownTest {

  @TempDir private Path root;

  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);
  private final WorktreeSetup setup = mock(WorktreeSetup.class);

  @Test
  void removesFreshWorktreeAndBranchWhenContextSetupFailsAfterCheckout() {
    TaskWorktreeGit worktreeGit =
        new TestTaskWorktreeGitBuilder(
                new FakeGitProcesses(),
                mock(RepositoryReads.class),
                mock(WorktreeCreation.class),
                worktreeDisposal)
            .build();
    NewTaskWorktrees worktrees =
        new TestNewTaskWorktreesBuilder(
                root,
                mock(ConfigService.class),
                TestStateServiceBuilder.stateService().withRoot(root).build(),
                worktreeGit,
                setup)
            .worktrees();
    doThrow(new IllegalStateException("provisioning failed")).when(setup).fill(any(), any(), any());

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-9", "proj").build(),
                new TestWorkspaceConfigBuilder(root).oneProject(),
                BranchStrategy.FRESH))
        .isInstanceOf(IllegalStateException.class);

    verify(worktreeDisposal)
        .removeWorktree(
            root.resolve("repo"),
            root.resolve("data/tasks/ABC-9/worktrees/proj"),
            "ABC-9",
            new Teardown("proj", "ABC-9", List.of(), Duration.ofMinutes(20)));
  }
}
