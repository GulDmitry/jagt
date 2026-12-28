package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.jagt.orchestrator.config.session.SessionsConfig;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeGitProcesses;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class NewTaskWorktreesRefusalsTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final FakeGitProcesses git = new FakeGitProcesses();
  private final RepositoryReads repositoryReads = mock(RepositoryReads.class);
  private final WorktreeCreation worktreeCreation = mock(WorktreeCreation.class);
  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);
  private final WorktreeSetup setup = mock(WorktreeSetup.class);
  private StateService state;
  private NewTaskWorktrees worktrees;
  private ConfigFile oneProject;

  @BeforeEach
  void setUp() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    TestWorkspaceConfigBuilder workspace = new TestWorkspaceConfigBuilder(root);
    oneProject = workspace.oneProject();
    TaskWorktreeGit worktreeGit =
        new TestTaskWorktreeGitBuilder(git, repositoryReads, worktreeCreation, worktreeDisposal)
            .build();
    worktrees =
        new TestNewTaskWorktreesBuilder(root, config, state, worktreeGit, setup).worktrees();
  }

  @ParameterizedTest
  @ValueSource(strings = {"../escape", "a b", "-lead", "feature/", "feature//x", "x.lock"})
  void rejectsTaskIdBeforeTouchingGitWhenGitWouldRefuseItAsBranch(String unsafeTaskId) {
    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder(unsafeTaskId, "proj").build(),
                ConfigFile.defaults(),
                BranchStrategy.FRESH))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("is not a branch name");
    verifyNoInteractions(repositoryReads);
  }

  @ParameterizedTest
  @CsvSource({"main,", "Main,", "origin/main,", "dev,", "release,release"})
  void refusesTaskWhoseBranchIsSharedOneBeforeTouchingGit(String taskId, String baseBranch) {
    ConfigFile configured =
        ConfigFile.defaults()
            .withProjects(
                Map.of(
                    "proj",
                    new ProjectConfig(
                        root.resolve("repo").toString(),
                        "origin/main",
                        "refs/heads/dev",
                        List.of())));

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder(taskId, "proj").baseBranch(baseBranch).build(),
                configured,
                BranchStrategy.RESUME))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("would be the shared branch");
    verifyNoInteractions(repositoryReads);
  }

  @Test
  void refusesBaseBranchGitWouldReadAsAnOptionBeforeTouchingGit() {

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-42", "proj").baseBranch("--upload-pack=touch").build(),
                oneProject,
                BranchStrategy.FRESH))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("is not a branch name: it starts with '-'");
    verifyNoInteractions(repositoryReads);
  }

  @Test
  void refusesSecondTaskWhoseBranchBecomesTheDirectoryOfLiveOne() {
    state.putTask(
        "feature/ABC-42",
        TaskStateBuilder.of("proj", "/first", TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.alias("f1"))
            .build());

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("feature-ABC-42", "proj").build(),
                ConfigFile.defaults(),
                BranchStrategy.FRESH))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("both become the directory feature-ABC-42");
  }

  @Test
  void refusesTaskAlreadyOnTheBoardSayingSo() {
    state.putTask("ABC-42", aliasedTask("proj", "/first", TaskStatus.IN_PROGRESS).build());

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-42", "proj").build(),
                ConfigFile.defaults(),
                BranchStrategy.RECREATE))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE))
        .hasMessage(
            "Task ABC-42 is already on the board. Open its tab to resume it,"
                + " or press done on it to start over.");
  }

  @Test
  void refusesTheFiftyFirstTaskAsTheStateNotTheCall() throws Exception {
    Files.writeString(
        root.resolve("state.json"),
        """
        {"tasks":{"T01":{},"T02":{},"T03":{},"T04":{},"T05":{},"T06":{},"T07":{},"T08":{},
        "T09":{},"T10":{},"T11":{},"T12":{},"T13":{},"T14":{},"T15":{},"T16":{},
        "T17":{},"T18":{},"T19":{},"T20":{},"T21":{},"T22":{},"T23":{},"T24":{},
        "T25":{},"T26":{},"T27":{},"T28":{},"T29":{},"T30":{},"T31":{},"T32":{},
        "T33":{},"T34":{},"T35":{},"T36":{},"T37":{},"T38":{},"T39":{},"T40":{},
        "T41":{},"T42":{},"T43":{},"T44":{},"T45":{},"T46":{},"T47":{},"T48":{},
        "T49":{},"T50":{}}}\
        """);

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-99", "proj").build(),
                ConfigFile.defaults(),
                BranchStrategy.FRESH))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE))
        .hasMessageContaining("50 tasks are already open");
  }

  @Test
  void refusesTheTaskPastTheConfiguredCap() throws Exception {
    Files.writeString(root.resolve("state.json"), "{\"tasks\":{\"T01\":{},\"T02\":{}}}");

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-99", "proj").build(),
                ConfigFile.defaults()
                    .withSessions(new SessionsConfig(null, null, null, null, null, 2, null)),
                BranchStrategy.FRESH))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE))
        .hasMessageContaining("2 tasks are already open");
  }

  @Test
  void refusesProjectKeyThatIsNotPlainBeforeTouchingGit() {
    ConfigFile configured =
        ConfigFile.defaults()
            .withProjects(
                Map.of(
                    "bad key",
                    new ProjectConfig(
                        root.resolve("repo").toString(), "origin/main", null, List.of())));

    assertThatThrownBy(() ->
            worktrees.cut(
                NewTask.builder("ABC-42", "bad key").build(), configured, BranchStrategy.FRESH))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Argument 'projectKey' must match");
    verifyNoInteractions(repositoryReads);
  }
}
