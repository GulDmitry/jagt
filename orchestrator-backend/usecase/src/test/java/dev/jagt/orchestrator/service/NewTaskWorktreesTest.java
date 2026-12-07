package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeGitProcesses;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NewTaskWorktreesTest {

  private static final String PARENT_ON_ORIGIN =
      "git ls-remote --exit-code --heads origin feature/parent";

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final FakeGitProcesses git = new FakeGitProcesses();
  private final RepositoryReads repositoryReads = mock(RepositoryReads.class);
  private final WorktreeCreation worktreeCreation = mock(WorktreeCreation.class);
  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);
  private final WorktreeSetup setup = mock(WorktreeSetup.class);
  private NewTaskWorktrees worktrees;
  private ConfigFile oneProject;
  private ConfigFile apiWeb;

  @BeforeEach
  void setUp() {
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    TestWorkspaceConfigBuilder workspace = new TestWorkspaceConfigBuilder(root);
    oneProject = workspace.oneProject();
    apiWeb = workspace.apiWeb();
    TaskWorktreeGit worktreeGit =
        new TestTaskWorktreeGitBuilder(git, repositoryReads, worktreeCreation, worktreeDisposal)
            .build();
    worktrees =
        new TestNewTaskWorktreesBuilder(root, config, state, worktreeGit, setup).worktrees();
  }

  @Test
  void cutsOneFlatWorktreeUnderTheDataFolderWhileTheRepositoryStaysWhereItIs() {

    worktrees.cut(
        NewTask.builder("feature/ABC-42", "proj").build(), oneProject, BranchStrategy.FRESH);

    verify(worktreeCreation)
        .createWorktree(
            root.resolve("repo"),
            root.resolve("data/tasks/feature-ABC-42/worktrees/proj"),
            "feature/ABC-42",
            "origin/main",
            BranchStrategy.FRESH);
  }

  @Test
  void cutsTheFiftiethTask() throws Exception {
    Files.writeString(
        root.resolve("state.json"),
        """
        {"tasks":{"T01":{},"T02":{},"T03":{},"T04":{},"T05":{},"T06":{},"T07":{},"T08":{},
        "T09":{},"T10":{},"T11":{},"T12":{},"T13":{},"T14":{},"T15":{},"T16":{},
        "T17":{},"T18":{},"T19":{},"T20":{},"T21":{},"T22":{},"T23":{},"T24":{},
        "T25":{},"T26":{},"T27":{},"T28":{},"T29":{},"T30":{},"T31":{},"T32":{},
        "T33":{},"T34":{},"T35":{},"T36":{},"T37":{},"T38":{},"T39":{},"T40":{},
        "T41":{},"T42":{},"T43":{},"T44":{},"T45":{},"T46":{},"T47":{},"T48":{},
        "T49":{}}}\
        """);

    worktrees.cut(NewTask.builder("ABC-99", "proj").build(), oneProject, BranchStrategy.FRESH);

    verify(worktreeCreation)
        .createWorktree(
            root.resolve("repo"),
            root.resolve("data/tasks/ABC-99/worktrees/proj"),
            "ABC-99",
            "origin/main",
            BranchStrategy.FRESH);
  }

  @Test
  void cutsOneWorktreePerProjectFromEachProjectsOwnBase() {

    List<NewRepo> repos =
        worktrees.cut(
            NewTask.builder("ABC-7", "api").alsoIn(List.of("web")).build(),
            apiWeb,
            BranchStrategy.FRESH);

    assertThat(repos).extracting(NewRepo::project).containsExactly("api", "web");
    verify(worktreeCreation)
        .createWorktree(
            root.resolve("api-repo"),
            root.resolve("data/tasks/ABC-7/worktrees/api"),
            "ABC-7",
            "origin/main",
            BranchStrategy.FRESH);
    verify(worktreeCreation)
        .createWorktree(
            root.resolve("web-repo"),
            root.resolve("data/tasks/ABC-7/worktrees/web"),
            "ABC-7",
            "origin/release",
            BranchStrategy.FRESH);
  }

  @Test
  void refusesTheWholeTaskWhenOneOfItsProjectsIsUnknown() {
    ConfigFile configured =
        ConfigFile.defaults()
            .withProjects(
                Map.of(
                    "api",
                    new ProjectConfig(
                        root.resolve("api-repo").toString(), "origin/main", null, List.of())));

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-6", "api").alsoIn(List.of("nope")).build(),
                configured,
                BranchStrategy.FRESH))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Unknown project 'nope'");

    verify(worktreeCreation, never()).createWorktree(any(), any(), any(), any(), any());
  }

  @Test
  void cutsTheWorktreeFromTheBranchTheHumanNamed() {
    git.answer(root.resolve("repo"), PARENT_ON_ORIGIN, 0, "");

    worktrees.cut(
        NewTask.builder("ABC-3", "proj").baseBranch("origin/feature/parent").build(),
        oneProject,
        BranchStrategy.FRESH);

    verify(worktreeCreation)
        .createWorktree(
            root.resolve("repo"),
            root.resolve("data/tasks/ABC-3/worktrees/proj"),
            "ABC-3",
            "feature/parent",
            BranchStrategy.FRESH);
  }

  @Test
  void cutsTheWorktreeFromTheBranchNamedUnderTheProjectsOwnRemote() {
    ConfigFile configured =
        ConfigFile.defaults()
            .withProjects(
                Map.of(
                    "proj",
                    TestProjectConfigBuilder.projectConfig()
                        .withPath(root.resolve("repo").toString())
                        .withBaseBranch("upstream/main")
                        .withDeployBranch(null)
                        .withRemote("upstream")
                        .build()));
    git.answer(root.resolve("repo"), PARENT_ON_ORIGIN, 0, "");

    worktrees.cut(
        NewTask.builder("ABC-3", "proj").baseBranch("upstream/feature/parent").build(),
        configured,
        BranchStrategy.FRESH);

    verify(worktreeCreation)
        .createWorktree(
            root.resolve("repo"),
            root.resolve("data/tasks/ABC-3/worktrees/proj"),
            "ABC-3",
            "feature/parent",
            BranchStrategy.FRESH);
  }

  @Test
  void refusesBaseBranchOriginDoesNotHaveBeforeCreatingAnything() {

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-5", "proj").baseBranch("feature/typo").build(),
                oneProject,
                BranchStrategy.FRESH))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("does not exist on proj's origin");

    verify(worktreeCreation, never()).createWorktree(any(), any(), any(), any(), any());
  }

  @Test
  void namesTheRepositoryWhoseOriginIsMissingTheBaseBranch() {
    git.answer(root.resolve("api-repo"), PARENT_ON_ORIGIN, 0, "");

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-3", "api")
                    .alsoIn(List.of("web"))
                    .baseBranch("feature/parent")
                    .build(),
                apiWeb,
                BranchStrategy.FRESH))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("does not exist on web's origin");

    verify(worktreeCreation, never()).createWorktree(any(), any(), any(), any(), any());
  }
}
