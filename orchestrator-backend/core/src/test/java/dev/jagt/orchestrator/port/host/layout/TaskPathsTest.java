package dev.jagt.orchestrator.port.host.layout;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class TaskPathsTest {

  @Test
  void keepsEveryFileOfTaskInItsOwnFolderWhateverTheStateFile() {
    TaskPaths tasks = new TaskPaths(new Layout(Path.of("/d"), Path.of("/s/own.json")));

    assertThat(tasks.worktree("ABC-1", "web")).isEqualTo(Path.of("/d/tasks/ABC-1/worktrees/web"));
    assertThat(tasks.deployWorktree("ABC-1", "web"))
        .isEqualTo(Path.of("/d/tasks/ABC-1/worktrees/web-deploy"));
    assertThat(tasks.revertWorktree("ABC-1", "web"))
        .isEqualTo(Path.of("/d/tasks/ABC-1/worktrees/web-revert"));
    assertThat(tasks.planBaseline("ABC-1")).isEqualTo(Path.of("/d/tasks/ABC-1/plan-baseline.md"));
    assertThat(tasks.ticketText("ABC-1")).isEqualTo(Path.of("/d/tasks/ABC-1/ticket-text.md"));
  }

  @Test
  void findsWhereAnOlderVersionCutWorktreesOfProject() {
    TaskPaths tasks = new TaskPaths(new Layout(Path.of("/d"), null));

    assertThat(tasks.legacyWorktrees("web")).isEqualTo(Path.of("/d/worktrees/web"));
  }
}
