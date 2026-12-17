package dev.jagt.orchestrator.capability.session;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.WorktreeSetup;
import dev.jagt.orchestrator.service.git.GitCommands;
import dev.jagt.orchestrator.service.worktree.LocalFiles;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RefreshFilesCapabilityTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final WorktreeSetup setup = mock(WorktreeSetup.class);
  private final GitCommands git = mock(GitCommands.class);
  private final ProjectConfig project = new ProjectConfig("/repo", "origin/main", null, List.of());
  private RefreshFilesCapability capability;

  @BeforeEach
  void taskInProjectProj() {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(config.project("proj")).thenReturn(project);
    when(git.run(Path.of("/wt"), List.of("git", "ls-files", "-z")))
        .thenReturn(new Processes.Result(0, "app/.env\0notes.txt\0", ""));
    capability = new RefreshFilesCapability(state, config, setup, git);
  }

  @Test
  void endsFinishedNamingTheFilesCopiedAndTheTrackedOnesLeft() {
    when(setup.refreshLocalFiles(project, Path.of("/wt"), Set.of("app/.env", "notes.txt")))
        .thenReturn(new LocalFiles.Refreshed(2, 1));

    Outcome outcome = capability.run("a1");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
    assertThat(outcome.message())
        .isEqualTo(
            "refresh ABC-1: finished, 2 file(s) copied from the base, 1 tracked by git left as"
                + " they are");
  }

  @Test
  void endsFailedNamingTheRepositoryAndTheCause() {
    when(setup.refreshLocalFiles(any(), any(), any()))
        .thenThrow(new UncheckedIOException("Cannot copy .env", new IOException("denied")));

    Outcome outcome = capability.run("a1");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
    assertThat(outcome.message()).isEqualTo("refresh ABC-1: failed in proj: Cannot copy .env");
  }
}
