package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.deploy.Conflict;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorktreeConflictsProgressTest {

  private final GitCommands git = mock(GitCommands.class);
  private final Path worktree = Path.of("/src/ABC-42-deploy");

  @Test
  void commitOnCleanTreeMovesTheProgressDigest() {
    when(git.run(worktree, List.of("git", "status", "--porcelain")))
        .thenReturn(new Processes.Result(0, "", ""));
    when(git.run(worktree, List.of("git", "diff"))).thenReturn(new Processes.Result(0, "", ""));
    when(git.run(worktree, List.of("git", "rev-parse", "HEAD")))
        .thenReturn(new Processes.Result(0, "aaa\n", ""), new Processes.Result(0, "bbb\n", ""));
    WorktreeConflicts conflicts = new WorktreeConflicts(git);

    Conflict.Progress before = conflicts.progress(worktree);
    Conflict.Progress after = conflicts.progress(worktree);

    assertThat(after.digest()).isNotEqualTo(before.digest());
  }
}
