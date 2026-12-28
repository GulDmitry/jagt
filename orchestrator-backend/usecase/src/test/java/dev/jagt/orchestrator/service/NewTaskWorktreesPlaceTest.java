package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.service.plan.Unplaceable;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeGitProcesses;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NewTaskWorktreesPlaceTest {

  private static final String PARENT_ON_ORIGIN =
      "git ls-remote --exit-code --heads origin feature/parent";

  @TempDir private Path root;

  private final WorktreeSetup setup = mock(WorktreeSetup.class);
  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);
  private final WorktreeCreation worktreeCreation = mock(WorktreeCreation.class);
  private final RepositoryReads repositoryReads = mock(RepositoryReads.class);
  private final FakeGitProcesses git = new FakeGitProcesses();
  private final ConfigService config = mock(ConfigService.class);
  private NewTaskWorktrees worktrees;
  private ConfigFile apiWebDev;
  private NewRepo apiRepo;

  @BeforeEach
  void setUp() {
    apiRepo =
        TestNewRepoBuilder.api(root)
            .withWorktree(Path.of("/ABC-1-api"))
            .withGitDir(Path.of("/api/.git"))
            .build();
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    TestWorkspaceConfigBuilder workspace = new TestWorkspaceConfigBuilder(root);
    apiWebDev = workspace.apiWebDev();
    TaskWorktreeGit worktreeGit =
        new TestTaskWorktreeGitBuilder(git, repositoryReads, worktreeCreation, worktreeDisposal)
            .build();
    worktrees =
        new TestNewTaskWorktreesBuilder(root, config, state, worktreeGit, setup).worktrees();
  }

  @Test
  void cutsWorktreePerRepositoryTheFirstBeingThePrimary() {
    when(config.load()).thenReturn(apiWebDev);

    List<NewRepo> placed =
        worktrees.place(
            NewTask.builder("ABC-9", "api").alsoIn(List.of("web")).build(), apiWebDev, _ -> {});

    assertThat(placed)
        .extracting(NewRepo::project, NewRepo::primary)
        .containsExactly(tuple("api", true), tuple("web", false));
    verify(worktreeCreation)
        .createWorktree(
            Path.of("/api"),
            root.resolve("data/tasks/ABC-9/worktrees/api"),
            "ABC-9",
            "origin/main",
            BranchStrategy.FRESH);
    verify(worktreeCreation)
        .createWorktree(
            Path.of("/web"),
            root.resolve("data/tasks/ABC-9/worktrees/web"),
            "ABC-9",
            "origin/main",
            BranchStrategy.FRESH);
    verify(setup, times(2)).fill(any(), any(), any());
  }

  @Test
  void resumesBranchHoldingOwnCommitsAndRecreatesLeftoverOneWhenPlacing() {
    when(config.load()).thenReturn(apiWebDev);
    git.answer(Path.of("/api"), "git rev-parse --verify --quiet refs/heads/ABC-9", 0, "");
    git.answer(Path.of("/api"), "git rev-list --count ^origin/main refs/heads/ABC-9", 0, "1");
    git.answer(Path.of("/web"), "git rev-list --count ^origin/main refs/heads/ABC-9", 0, "0");
    git.answer(Path.of("/web"), "git rev-parse --verify --quiet refs/heads/ABC-9", 0, "");

    worktrees.place(
        NewTask.builder("ABC-9", "api").alsoIn(List.of("web")).build(), apiWebDev, _ -> {});

    verify(worktreeCreation)
        .createWorktree(
            Path.of("/api"),
            root.resolve("data/tasks/ABC-9/worktrees/api"),
            "ABC-9",
            "origin/main",
            BranchStrategy.RESUME);
    verify(worktreeCreation)
        .createWorktree(
            Path.of("/web"),
            root.resolve("data/tasks/ABC-9/worktrees/web"),
            "ABC-9",
            "origin/main",
            BranchStrategy.RECREATE);
  }

  @Test
  void runsTheSetupOfEveryWorktreeItCutsWhenPlacing() {
    when(config.load()).thenReturn(apiWebDev);

    worktrees.place(
        NewTask.builder("ABC-9", "api").alsoIn(List.of("web")).build(), apiWebDev, _ -> {});

    verify(setup, times(2)).setUp(any(), any());
  }

  @Test
  void cutsNothingWhereProjectIsNotConfigured() {
    ConfigFile configured =
        ConfigFile.defaults()
            .withProjects(
                Map.of("api", new ProjectConfig("/api", "origin/main", "dev", List.of())));
    when(config.load()).thenReturn(configured);

    assertThatThrownBy(() ->
            worktrees.place(
                NewTask.builder("ABC-9", "api").alsoIn(List.of("billing")).build(),
                configured,
                _ -> {}))
        .isInstanceOfSatisfying(
            Unplaceable.class,
            unplaceable -> assertThat(unplaceable.projects()).containsExactly("billing"));

    verify(worktreeCreation, never()).createWorktree(any(), any(), any(), any(), any());
  }

  @Test
  void cutsNothingWhereTypedBaseBranchIsNotOnProjectsOrigin() {
    when(config.load()).thenReturn(apiWebDev);
    git.answer(Path.of("/api"), PARENT_ON_ORIGIN, 0, "");

    assertThatThrownBy(() ->
            worktrees.place(
                NewTask.builder("ABC-9", "api")
                    .alsoIn(List.of("web"))
                    .baseBranch("feature/parent")
                    .build(),
                apiWebDev,
                _ -> {}))
        .isInstanceOfSatisfying(
            Unplaceable.class,
            unplaceable -> assertThat(unplaceable.projects()).containsExactly("web"));

    verify(worktreeCreation, never()).createWorktree(any(), any(), any(), any(), any());
  }

  @Test
  void removesTheFirstWorktreeWhereTheSecondCutFailsWhenPlacing() {
    when(config.load()).thenReturn(apiWebDev);
    doThrow(new IllegalStateException("git failed"))
        .when(worktreeCreation)
        .createWorktree(
            Path.of("/web"),
            root.resolve("data/tasks/ABC-9/worktrees/web"),
            "ABC-9",
            "origin/main",
            BranchStrategy.FRESH);

    assertThatThrownBy(() ->
            worktrees.place(
                NewTask.builder("ABC-9", "api").alsoIn(List.of("web")).build(), apiWebDev, _ -> {}))
        .isInstanceOf(IllegalStateException.class);

    verify(worktreeDisposal)
        .removeWorktree(
            eq(Path.of("/api")),
            eq(root.resolve("data/tasks/ABC-9/worktrees/api")),
            eq("ABC-9"),
            any());
    verify(worktreeDisposal, never()).removeWorktree(eq(Path.of("/web")), any(), any(), any());
  }

  @Test
  void removesEveryWorktreeWhereTheRegistrationFailsWhenPlacing() {
    when(config.load()).thenReturn(apiWebDev);

    assertThatThrownBy(() ->
            worktrees.place(
                NewTask.builder("ABC-9", "api").alsoIn(List.of("web")).build(),
                apiWebDev,
                _ -> {
                  throw new IllegalStateException("state not written");
                }))
        .isInstanceOf(IllegalStateException.class);

    verify(worktreeDisposal)
        .removeWorktree(
            eq(Path.of("/api")),
            eq(root.resolve("data/tasks/ABC-9/worktrees/api")),
            eq("ABC-9"),
            any());
    verify(worktreeDisposal)
        .removeWorktree(
            eq(Path.of("/web")),
            eq(root.resolve("data/tasks/ABC-9/worktrees/web")),
            eq("ABC-9"),
            any());
  }

  @Test
  void trustsWhatGitObeysAroundTheWorktreesJustCut() {
    when(repositoryReads.gitState(List.of(Path.of("/ABC-1-api"))))
        .thenReturn(Map.of("core.editor in /api/.git/config", "a1"));

    assertThat(worktrees.trust(List.of(apiRepo)))
        .isEqualTo(GitTrust.of(Map.of("core.editor in /api/.git/config", "a1")));
  }

  @Test
  void trustsNothingWhereGitStateCannotBeRead() {
    when(repositoryReads.gitState(any()))
        .thenThrow(new IllegalStateException("git rev-parse failed"));

    assertThat(worktrees.trust(List.of(apiRepo))).isNull();
  }
}
