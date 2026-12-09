package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.testing.FakeGitProcesses;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NewTaskWorktreesLifecycleTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final FakeGitProcesses git = new FakeGitProcesses();
  private final RepositoryReads repositoryReads = mock(RepositoryReads.class);
  private final WorktreeCreation worktreeCreation = mock(WorktreeCreation.class);
  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);
  private final WorktreeSetup setup = mock(WorktreeSetup.class);
  private StateService state;
  private NewRepo apiRepo;
  private NewTaskWorktrees worktrees;
  private ConfigFile oneProject;
  private ConfigFile apiWeb;

  @BeforeEach
  void setUp() {
    apiRepo =
        TestNewRepoBuilder.api(root)
            .withWorktree(Path.of("/ABC-1-api"))
            .withGitDir(Path.of("/api/.git"))
            .build();
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    TaskWorktreeGit worktreeGit =
        new TestTaskWorktreeGitBuilder(git, repositoryReads, worktreeCreation, worktreeDisposal)
            .build();
    TestWorkspaceConfigBuilder workspace = new TestWorkspaceConfigBuilder(root);
    oneProject = workspace.oneProject();
    apiWeb = workspace.apiWeb();
    worktrees =
        new TestNewTaskWorktreesBuilder(root, config, state, worktreeGit, setup).worktrees();
  }

  @Test
  void removesFreshWorktreeAndBranchWhenContextSetupFailsAfterCheckout() {
    doThrow(new IllegalStateException("provisioning failed")).when(setup).fill(any(), any(), any());

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-9", "proj").build(), oneProject, BranchStrategy.FRESH))
        .isInstanceOf(IllegalStateException.class);

    verify(worktreeDisposal)
        .removeWorktree(
            root.resolve("repo"), root.resolve("data/tasks/ABC-9/worktrees/proj"), "ABC-9");
  }

  @Test
  void keepsResumedBranchWhenTheUnwindRemovesItsWorktree() {
    doThrow(new IllegalStateException("provisioning failed")).when(setup).fill(any(), any(), any());

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-4", "proj").build(), oneProject, BranchStrategy.RESUME))
        .isInstanceOf(IllegalStateException.class);

    verify(worktreeDisposal)
        .removeWorktree(
            root.resolve("repo"), root.resolve("data/tasks/ABC-4/worktrees/proj"), null);
  }

  @Test
  void unwindsTheWorktreesItAlreadyCutWhenLaterRepositoryFails() {
    doNothing()
        .doThrow(new IllegalStateException("second repo failed"))
        .when(setup)
        .fill(any(), any(), any());

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-8", "api").alsoIn(List.of("web")).build(),
                apiWeb,
                BranchStrategy.FRESH))
        .isInstanceOf(IllegalStateException.class);

    verify(worktreeDisposal)
        .removeWorktree(
            root.resolve("api-repo"), root.resolve("data/tasks/ABC-8/worktrees/api"), "ABC-8");
    verify(worktreeDisposal)
        .removeWorktree(
            root.resolve("web-repo"), root.resolve("data/tasks/ABC-8/worktrees/web"), "ABC-8");
  }

  @Test
  void removesTheBranchItCreatedAndLeavesTheRepositoryAloneWhenRegistrationFailedAfterTheCut() {

    worktrees.uncut(
        NewTask.builder("ABC-1", "api").build(), List.of(apiRepo), BranchStrategy.FRESH);

    verify(worktreeDisposal).removeWorktree(Path.of("/api"), Path.of("/ABC-1-api"), "ABC-1");
    assertThat(git.ran()).doesNotContain("/api|git switch ABC-1");
  }

  @Test
  void keepsTheResumedBranchAndGivesTheRepositoryBackWhenRegistrationFailedAfterTheCut() {
    git.answer(Path.of("/api"), "git rev-parse HEAD", 0, "abc")
        .answer(Path.of("/api"), "git rev-parse ABC-1", 0, "abc");

    worktrees.uncut(
        NewTask.builder("ABC-1", "api").build(), List.of(apiRepo), BranchStrategy.RESUME);

    verify(worktreeDisposal).removeWorktree(Path.of("/api"), Path.of("/ABC-1-api"), null);
    assertThat(git.ran()).contains("/api|git switch ABC-1");
  }

  @Test
  void runsTheSetupOfEveryWorktreeCutBeforeTheTaskStarts() {
    List<NewRepo> cut =
        worktrees.cut(
            NewTask.builder("ABC-8", "api").alsoIn(List.of("web")).build(),
            apiWeb,
            BranchStrategy.FRESH);

    worktrees.setUp(NewTask.builder("ABC-8", "api").alsoIn(List.of("web")).build(), cut);

    verify(setup, times(2)).setUp(any(), any());
  }

  @Test
  void handsBackTheScratchFolderOfTaskThatPlansBeforeItHasRepository() {
    NewTask request = NewTask.unplacedBuilder("ABC-9").build();
    when(setup.scratch(request)).thenReturn(root.resolve("scratch/ABC-9"));

    Path folder = worktrees.scratch(request, ConfigFile.defaults());

    assertThat(folder).isEqualTo(root.resolve("scratch/ABC-9"));
  }

  @Test
  void refusesScratchFolderForTaskNameAnotherTaskHolds() {
    state.putTask("ABC-9", TaskStateBuilder.of("proj", "/first", TaskStatus.IN_PROGRESS).build());

    assertThatThrownBy(() ->
            worktrees.scratch(NewTask.unplacedBuilder("ABC-9").build(), ConfigFile.defaults()))
        .isInstanceOf(Refusal.class);
    verifyNoInteractions(setup);
  }
}
