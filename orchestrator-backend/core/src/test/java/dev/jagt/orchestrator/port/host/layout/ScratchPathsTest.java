package dev.jagt.orchestrator.port.host.layout;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ScratchPathsTest {

  private final Layout layout = new Layout(Path.of("/d"), null);
  private final ScratchPaths scratch = new ScratchPaths(layout, new TaskPaths(layout));

  @Test
  void keepsTheScratchOfTaskInItsFolder() {
    assertThat(scratch.scratch("ABC-1")).isEqualTo(Path.of("/d/tasks/ABC-1/scratch"));
  }

  @Test
  void knowsTheScratchOfTheTaskInItsFolderOrWhereAnOlderVersionCutIt() {
    assertThat(scratch.isScratchOf(Path.of("/d/tasks/ABC-1/scratch"), "ABC-1")).isTrue();
    assertThat(scratch.isScratchOf(Path.of("/older/scratch/ABC-1"), "ABC-1")).isTrue();
    assertThat(scratch.isScratchOf(Path.of("/older/scratch/ABC-2"), "ABC-1")).isFalse();
    assertThat(scratch.isScratchOf(Path.of("/elsewhere/ABC-1"), "ABC-1")).isFalse();
    assertThat(scratch.isScratchOf(Path.of("/d/tasks/ABC-1/worktrees/web"), "ABC-1")).isFalse();
  }

  @Test
  void stopsGitAtTheTasksFolderOrAtTheScratchFolderAnOlderVersionUsed() {
    assertThat(scratch.scratchCeiling(Path.of("/d/tasks/ABC-1/scratch")))
        .isEqualTo(Path.of("/d/tasks"));
    assertThat(scratch.scratchCeiling(Path.of("/older/scratch/ABC-1")))
        .isEqualTo(Path.of("/older/scratch"));
    assertThat(scratch.scratchCeiling(Path.of("/d/tasks/ABC-1/worktrees/web"))).isNull();
  }
}
