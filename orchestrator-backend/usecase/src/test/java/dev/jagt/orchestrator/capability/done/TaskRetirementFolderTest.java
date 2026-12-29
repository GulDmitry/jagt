package dev.jagt.orchestrator.capability.done;

import static dev.jagt.orchestrator.capability.done.TaskRetirementWorldModel.taskRetirement;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.capability.session.TaskViewer;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.RetiredWorktrees;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskRetirementFolderTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private OrchestratorPaths paths;
  private TaskRetirement retirement;

  @BeforeEach
  void retirementOverStateInTheTempRoot() {
    StateService state = stateService().withRoot(root).build();
    paths = orchestratorPaths().withRoot(root).build();
    retirement =
        taskRetirement()
            .build(state, config, mock(RetiredWorktrees.class), mock(TaskViewer.class), paths);
    state.putTask("ABC-1", aliasedTask("demo", "/wt", TaskStatus.DONE).build());
    when(config.load()).thenReturn(ConfigFile.defaults());
  }

  @Test
  @Tag("scenario:archives/a-done-task-leaves-only-build-output")
  void deletesTheWholeTaskFolderWhereOnlyBuildOutputAndThePlanBaselineRemain() throws IOException {
    Path build = paths.task("ABC-1").resolve("worktrees/demo/build");
    Files.createDirectories(build);
    Files.writeString(build.resolve("out.txt"), "output");
    Files.writeString(paths.planBaseline("ABC-1"), "old plan");

    retirement.retire("a1");

    assertThat(paths.task("ABC-1")).doesNotExist();
  }

  @Test
  @Tag("scenario:archives/a-done-task-leaves-only-build-output")
  void deletesTheTaskFolderWhereOnlyThePlanBaselineRemainsAndNoWorktreesFolderExists()
      throws IOException {
    Files.createDirectories(paths.task("ABC-1"));
    Files.writeString(paths.planBaseline("ABC-1"), "old plan");

    retirement.retire("a1");

    assertThat(paths.task("ABC-1")).doesNotExist();
  }

  @Test
  @Tag("scenario:archives/a-checkout-still-stands")
  void keepsTheTaskFolderWhereOneWorktreeStillHoldsItsGitEntry() throws IOException {
    Path worktree = paths.task("ABC-1").resolve("worktrees/demo");
    Files.createDirectories(worktree);
    Files.writeString(worktree.resolve(".git"), "gitdir: /repo/.git/worktrees/ABC-1");
    Files.writeString(worktree.resolve("work.txt"), "unshipped work");

    retirement.retire("a1");

    assertThat(worktree.resolve("work.txt")).exists();
  }
}
