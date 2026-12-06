package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RevertStateTest {

  @TempDir private Path repo;
  @TempDir private Path worktree;
  private final GitCommands git = mock(GitCommands.class);
  private final DeployWorktreePaths worktrees = mock(DeployWorktreePaths.class);
  private final WorktreeConflicts conflicts = mock(WorktreeConflicts.class);
  private final RevertState state = new RevertState(git, worktrees, conflicts);

  @Test
  void listsTheUnmergedPathsOfTheTasksRevertWorktreeWhenItExists() {
    when(worktrees.revert(repo, "ABC-1")).thenReturn(worktree);
    when(git.worktreeOwner(worktree)).thenReturn(Optional.of(repo));
    when(conflicts.unmergedPaths(worktree)).thenReturn("a.txt\nb.txt");

    String unmerged = state.revertUnmerged(repo, "ABC-1");

    assertThat(unmerged).isEqualTo("a.txt\nb.txt");
  }
}
