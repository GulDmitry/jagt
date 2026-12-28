package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeGitProcesses;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoAttachTest {

  private static final String WORKTREES = "git worktree list --porcelain";

  private static final String HELD_ABC_7 = "/cut-by-hand\nbranch refs/heads/ABC-7\n";

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final FakeGitProcesses git = new FakeGitProcesses();
  private final RepositoryReads repositoryReads = mock(RepositoryReads.class);
  private final WorktreeCreation worktreeCreation = mock(WorktreeCreation.class);
  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);
  private final WorktreeSetup setup = mock(WorktreeSetup.class);
  private StateService state;
  private RepoAttach attach;
  private ConfigFile registryMain;
  private ConfigFile registryRelease;
  private TaskState attaching;

  @BeforeEach
  void setUp() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    TestWorkspaceConfigBuilder workspace = new TestWorkspaceConfigBuilder(root);
    registryMain = workspace.registryOn("origin/main");
    registryRelease = workspace.registryOn("origin/release");
    attaching = workspace.attaching();
    TaskWorktreeGit worktreeGit =
        new TestTaskWorktreeGitBuilder(git, repositoryReads, worktreeCreation, worktreeDisposal)
            .build();
    attach = new TestRepoAttachBuilder(root, config, state, worktreeGit, setup).build();
  }

  @Test
  void cutsTheTaskBranchInTheRequestedProjectFromThatProjectsOwnBase() {
    when(config.load()).thenReturn(registryRelease);
    state.putTask("ABC-7", attaching);

    attach.attach("ABC-7", "registry", registryRelease);

    verify(worktreeCreation)
        .createWorktree(
            root.resolve("registry-repo"),
            root.resolve("data/tasks/ABC-7/worktrees/registry"),
            "ABC-7",
            "origin/release",
            BranchStrategy.FRESH);
  }

  @Test
  void registersTheAttachedRepositoryAfterTheSessionsOwnAndEndsTheRequest() {
    when(config.load()).thenReturn(registryMain);
    state.putTask("ABC-7", attaching);

    attach.attach("ABC-7", "registry", registryMain);

    TaskState task = state.task("ABC-7").orElseThrow();
    assertThat(task.placement().projects()).containsExactly("api", "registry");
    assertThat(task.work().repoRequest()).isNull();
  }

  @Test
  void writesEveryWorktreeAgainForTheSetThatNowIncludesTheNewOne() {
    when(config.load()).thenReturn(registryMain);
    state.putTask("ABC-7", attaching);

    NewRepo added = attach.attach("ABC-7", "registry", registryMain);

    verify(setup)
        .attach(
            any(),
            eq(added),
            argThat(all ->
                all.stream().map(NewRepo::project).toList().equals(List.of("api", "registry"))));
  }

  @Test
  void leavesNothingOfTheNewWorktreeAndKeepsTheRequestWhenWritingItFails() {
    when(config.load()).thenReturn(registryMain);
    state.putTask("ABC-7", attaching);
    doThrow(new IllegalStateException("provisioning failed"))
        .when(setup)
        .attach(any(), any(), any());

    assertThatThrownBy(() -> attach.attach("ABC-7", "registry", registryMain))
        .isInstanceOf(IllegalStateException.class);

    verify(worktreeDisposal)
        .removeWorktree(
            eq(root.resolve("registry-repo")),
            eq(root.resolve("data/tasks/ABC-7/worktrees/registry")),
            eq("ABC-7"),
            any());
    TaskState task = state.task("ABC-7").orElseThrow();
    assertThat(task.placement().projects()).containsExactly("api");
    assertThat(task.work().repoRequest()).isEqualTo("registry");
  }

  @Test
  void runsTheSetupInTheWorktreeItCutForTheAddedRepository() {
    when(config.load()).thenReturn(registryMain);
    state.putTask("ABC-7", attaching);

    NewRepo added = attach.attach("ABC-7", "registry", registryMain);

    verify(setup).setUp(any(), eq(added));
  }

  @Test
  void trustsTheAddedRepositorysGitStateAsItStandsAndKeepsTheRecordOfTheOthers() {
    when(config.load()).thenReturn(registryMain);
    when(repositoryReads.gitState(List.of(root.resolve("data/tasks/ABC-7/worktrees/registry"))))
        .thenReturn(Map.of("core.bare in registry", "d2"));
    state.putTask(
        "ABC-7",
        attaching.withGate(g -> g.withGitTrust(GitTrust.of(Map.of("core.bare in api", "d1")))));

    attach.attach("ABC-7", "registry", registryMain);

    assertThat(
            Objects.requireNonNull(state.task("ABC-7").orElseThrow().gate().gitTrust()).recorded())
        .isEqualTo(Map.of("core.bare in api", "d1", "core.bare in registry", "d2"));
  }

  @Test
  void refusesProjectTheTaskAlreadyWorksInBeforeCuttingAnything() {
    when(config.load()).thenReturn(registryMain);
    state.putTask("ABC-7", attaching);

    assertThatThrownBy(() -> attach.attach("ABC-7", "api", registryMain))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE));

    verify(worktreeCreation, never()).createWorktree(any(), any(), any(), any(), any());
  }

  @Nested
  class WhereTheBranchAlreadyStands {

    @Test
    void adoptsWorktreeAlreadyStandingOnTheTaskBranchInsteadOfCuttingOne() {
      when(config.load()).thenReturn(registryRelease);
      git.answer(root.resolve("registry-repo"), WORKTREES, 0, "worktree " + root + HELD_ABC_7);
      state.putTask("ABC-7", attaching);

      attach.attach("ABC-7", "registry", registryRelease);

      verify(worktreeCreation, never()).createWorktree(any(), any(), any(), any(), any());
      assertThat(state.task("ABC-7").orElseThrow().repos())
          .extracting(TaskRepo::worktreePath)
          .containsExactly(
              root.resolve("data/tasks/ABC-7/worktrees/api").toString(),
              root.resolve("cut-by-hand").toString());
    }

    @Test
    void runsNoSetupInWorktreeStandingOnTheTaskBranchThatJagtDidNotCut() {
      when(config.load()).thenReturn(registryRelease);
      git.answer(root.resolve("registry-repo"), WORKTREES, 0, "worktree " + root + HELD_ABC_7);
      state.putTask("ABC-7", attaching);

      attach.attach("ABC-7", "registry", registryRelease);

      verify(setup, never()).setUp(any(), any());
    }

    @Test
    void leavesAnAdoptedWorktreeAndItsWorkInPlaceWhenWritingItFails() {
      when(config.load()).thenReturn(registryRelease);
      git.answer(root.resolve("registry-repo"), WORKTREES, 0, "worktree " + root + HELD_ABC_7);
      state.putTask("ABC-7", attaching);
      doThrow(new IllegalStateException("provisioning failed"))
          .when(setup)
          .attach(any(), any(), any());

      assertThatThrownBy(() -> attach.attach("ABC-7", "registry", registryRelease))
          .isInstanceOf(IllegalStateException.class);

      verify(worktreeDisposal, never()).removeWorktree(any(), any(), any(), any());
    }
  }
}
