package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.git.BranchQueries;
import dev.jagt.orchestrator.service.git.CheckoutFreeing;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.service.plan.Unplaceable;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeGitProcesses;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class NewTaskWorktreesTest {

  private static final String PARENT_ON_ORIGIN =
      "git ls-remote --exit-code --heads origin feature/parent";

  private static final String WORKTREES = "git worktree list --porcelain";

  private static final String HELD_ABC_7 = "/cut-by-hand\nbranch refs/heads/ABC-7\n";

  private static final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {});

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
  private ConfigFile registryMain;
  private ConfigFile registryRelease;
  private ConfigFile apiWeb;
  private ConfigFile apiWebDev;
  private TaskState attaching;
  private final NewRepo apiRepo =
      new NewRepo(
          "api",
          new ProjectConfig("/api", "origin/main", null, List.of()),
          Path.of("/api"),
          Path.of("/ABC-1-api"),
          Path.of("/api/.git"),
          "origin/main",
          "git@host:api.git",
          true);

  @BeforeEach
  void setUp() {
    OrchestratorProperties properties =
        OrchestratorProperties.defaults()
            .withRoot(root.toString())
            .withData(root.resolve("data").toString())
            .withStateFile(root.resolve("state.json").toString());
    OrchestratorPaths paths = new OrchestratorPaths(properties, FakeHost.machine());
    state = new StateService(new JsonMapper(), paths, reducer, _ -> {});
    worktrees =
        new NewTaskWorktrees(
            config,
            state,
            new TaskWorktreeGit(
                new BranchQueries(git.commands()),
                repositoryReads,
                worktreeCreation,
                worktreeDisposal,
                new CheckoutFreeing(git.commands(), new BranchQueries(git.commands()))),
            setup,
            paths);
    oneProject =
        ConfigFile.defaults()
            .withProjects(
                Map.of(
                    "proj",
                    new ProjectConfig(
                        root.resolve("repo").toString(), "origin/main", null, List.of())));
    registryMain =
        ConfigFile.defaults()
            .withProjects(
                new LinkedHashMap<>(
                    Map.of(
                        "api",
                        new ProjectConfig(
                            root.resolve("api-repo").toString(), "origin/main", null, List.of()),
                        "registry",
                        new ProjectConfig(
                            root.resolve("registry-repo").toString(),
                            "origin/main",
                            null,
                            List.of()))));
    registryRelease =
        ConfigFile.defaults()
            .withProjects(
                new LinkedHashMap<>(
                    Map.of(
                        "api",
                        new ProjectConfig(
                            root.resolve("api-repo").toString(), "origin/main", null, List.of()),
                        "registry",
                        new ProjectConfig(
                            root.resolve("registry-repo").toString(),
                            "origin/release",
                            null,
                            List.of()))));
    apiWeb =
        ConfigFile.defaults()
            .withProjects(
                new LinkedHashMap<>(
                    Map.of(
                        "api",
                        new ProjectConfig(
                            root.resolve("api-repo").toString(), "origin/main", null, List.of()),
                        "web",
                        new ProjectConfig(
                            root.resolve("web-repo").toString(),
                            "origin/release",
                            null,
                            List.of()))));
    apiWebDev =
        ConfigFile.defaults()
            .withProjects(
                new LinkedHashMap<>(
                    Map.of(
                        "api", new ProjectConfig("/api", "origin/main", "dev", List.of()),
                        "web", new ProjectConfig("/web", "origin/main", "dev", List.of()))));
    attaching =
        TaskState.builder(
                "api",
                root.resolve("data/tasks/ABC-7/worktrees/api").toString(),
                TaskStatus.IN_PROGRESS)
            .alias("a1")
            .repoRequest("registry")
            .build();
  }

  @Test
  void stepsOverWrittenNameLiveTaskAlreadyTookRatherThanRefusingIt() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    state.putTask(
        "split-the-mailer",
        TaskState.builder("proj", "/first", TaskStatus.IN_PROGRESS).alias("a1").build());

    assertThat(worktrees.freeTaskName("split-the-mailer", List.of("proj")))
        .isEqualTo("split-the-mailer-2");
  }

  @ParameterizedTest
  @CsvSource({"1, 0, FRESH", "0, 0, RECREATE", "0, 1, RESUME"})
  void intakeRecreatesOnlyLeftoverBranchHoldingNoWorkOfItsOwn(
      int branchExit, String commitsBeyondBase, BranchStrategy expected) {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("api", new ProjectConfig("/api", "origin/main", "dev", List.of()))));
    git.answer(Path.of("/api"), "git rev-parse --verify --quiet refs/heads/ABC-1", branchExit, "");
    git.answer(
        Path.of("/api"),
        "git rev-list --count ^origin/main refs/heads/ABC-1",
        0,
        commitsBeyondBase);

    assertThat(worktrees.strategyForExisting("ABC-1", "api")).isEqualTo(expected);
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
  void refusesSecondTaskWhoseBranchBecomesTheDirectoryOfLiveOne() {
    state.putTask(
        "feature/ABC-42",
        TaskState.builder("proj", "/first", TaskStatus.IN_PROGRESS).alias("f1").build());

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
    state.putTask(
        "ABC-42", TaskState.builder("proj", "/first", TaskStatus.IN_PROGRESS).alias("a1").build());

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
                    .withSessions(new ConfigFile.Sessions(null, null, null, null, null, 2)),
                BranchStrategy.FRESH))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE))
        .hasMessageContaining("2 tasks are already open");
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

  @Test
  void findsTheProjectHoldingBranchOfTheTaskAmongEveryConfiguredProjectWhenNoneIsNamed() {
    when(config.load()).thenReturn(apiWebDev);
    git.answer(Path.of("/web"), "git rev-parse --verify --quiet refs/heads/ABC-1", 0, "");

    assertThat(worktrees.existingBranchProject("ABC-1", null)).isEqualTo("web");
  }

  @Test
  void asksOnlyTheProjectsItWasGivenWhereTheBranchLivesInAnother() {
    when(config.load()).thenReturn(apiWebDev);
    git.answer(Path.of("/web"), "git rev-parse --verify --quiet refs/heads/ABC-1", 0, "");

    assertThat(worktrees.existingBranchProject("ABC-1", List.of("api"))).isNull();
  }

  @Test
  void stepsOverNineteenTakenNamesToTheTwentiethBeforeGivingUp() throws Exception {
    when(config.load()).thenReturn(ConfigFile.defaults());
    Files.writeString(
        root.resolve("state.json"),
        """
        {"tasks":{"mailer":{},"mailer-2":{},"mailer-3":{},"mailer-4":{},"mailer-5":{},"mailer-6":{},
        "mailer-7":{},"mailer-8":{},"mailer-9":{},"mailer-10":{},"mailer-11":{},"mailer-12":{},
        "mailer-13":{},"mailer-14":{},"mailer-15":{},"mailer-16":{},"mailer-17":{},"mailer-18":{},
        "mailer-19":{}}}\
        """);

    assertThat(worktrees.freeTaskName("mailer", List.of("proj"))).isEqualTo("mailer-20");
  }

  @Test
  void refusesToStepOverTwentyTakenNames() throws Exception {
    when(config.load()).thenReturn(ConfigFile.defaults());
    Files.writeString(
        root.resolve("state.json"),
        """
        {"tasks":{"mailer":{},"mailer-2":{},"mailer-3":{},"mailer-4":{},"mailer-5":{},"mailer-6":{},
        "mailer-7":{},"mailer-8":{},"mailer-9":{},"mailer-10":{},"mailer-11":{},"mailer-12":{},
        "mailer-13":{},"mailer-14":{},"mailer-15":{},"mailer-16":{},"mailer-17":{},"mailer-18":{},
        "mailer-19":{},"mailer-20":{}}}\
        """);

    assertThatThrownBy(() -> worktrees.freeTaskName("mailer", List.of("proj")))
        .isInstanceOf(Refusal.class)
        .hasMessage("20 tasks are already called 'mailer' — open the line with different words");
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
  void cutsTheTaskBranchInTheRequestedProjectFromThatProjectsOwnBase() {
    when(config.load()).thenReturn(registryRelease);
    state.putTask("ABC-7", attaching);

    worktrees.attach("ABC-7", "registry", registryRelease);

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

    worktrees.attach("ABC-7", "registry", registryMain);

    TaskState task = state.task("ABC-7").orElseThrow();
    assertThat(task.projects()).containsExactly("api", "registry");
    assertThat(task.work().repoRequest()).isNull();
  }

  @Test
  void writesEveryWorktreeAgainForTheSetThatNowIncludesTheNewOne() {
    when(config.load()).thenReturn(registryMain);
    state.putTask("ABC-7", attaching);

    NewRepo added = worktrees.attach("ABC-7", "registry", registryMain);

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

    assertThatThrownBy(() -> worktrees.attach("ABC-7", "registry", registryMain))
        .isInstanceOf(IllegalStateException.class);

    verify(worktreeDisposal)
        .removeWorktree(
            root.resolve("registry-repo"),
            root.resolve("data/tasks/ABC-7/worktrees/registry"),
            "ABC-7");
    TaskState task = state.task("ABC-7").orElseThrow();
    assertThat(task.projects()).containsExactly("api");
    assertThat(task.work().repoRequest()).isEqualTo("registry");
  }

  @Test
  void adoptsWorktreeAlreadyStandingOnTheTaskBranchInsteadOfCuttingOne() {
    when(config.load()).thenReturn(registryRelease);
    git.answer(root.resolve("registry-repo"), WORKTREES, 0, "worktree " + root + HELD_ABC_7);
    state.putTask("ABC-7", attaching);

    worktrees.attach("ABC-7", "registry", registryRelease);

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

    worktrees.attach("ABC-7", "registry", registryRelease);

    verify(setup, never()).setUp(any(), any());
  }

  @Test
  void runsTheSetupInTheWorktreeItCutForTheAddedRepository() {
    when(config.load()).thenReturn(registryMain);
    state.putTask("ABC-7", attaching);

    NewRepo added = worktrees.attach("ABC-7", "registry", registryMain);

    verify(setup).setUp(any(), eq(added));
  }

  @Test
  void leavesAnAdoptedWorktreeAndItsWorkInPlaceWhenWritingItFails() {
    when(config.load()).thenReturn(registryRelease);
    git.answer(root.resolve("registry-repo"), WORKTREES, 0, "worktree " + root + HELD_ABC_7);
    state.putTask("ABC-7", attaching);
    doThrow(new IllegalStateException("provisioning failed"))
        .when(setup)
        .attach(any(), any(), any());

    assertThatThrownBy(() -> worktrees.attach("ABC-7", "registry", registryRelease))
        .isInstanceOf(IllegalStateException.class);

    verify(worktreeDisposal, never()).removeWorktree(any(), any(), any());
  }

  @Test
  void trustsTheAddedRepositorysGitStateAsItStandsAndKeepsTheRecordOfTheOthers() {
    when(config.load()).thenReturn(registryMain);
    when(repositoryReads.gitState(List.of(root.resolve("data/tasks/ABC-7/worktrees/registry"))))
        .thenReturn(Map.of("core.bare in registry", "d2"));
    state.putTask(
        "ABC-7",
        TaskState.builder(
                "api",
                root.resolve("data/tasks/ABC-7/worktrees/api").toString(),
                TaskStatus.IN_PROGRESS)
            .alias("a1")
            .repoRequest("registry")
            .gitTrust(GitTrust.of(Map.of("core.bare in api", "d1")))
            .build());

    worktrees.attach("ABC-7", "registry", registryMain);

    assertThat(
            Objects.requireNonNull(state.task("ABC-7").orElseThrow().gate().gitTrust()).recorded())
        .isEqualTo(Map.of("core.bare in api", "d1", "core.bare in registry", "d2"));
  }

  @Test
  void refusesProjectTheTaskAlreadyWorksInBeforeCuttingAnything() {
    ConfigFile configured =
        ConfigFile.defaults()
            .withProjects(
                Map.of(
                    "api",
                    new ProjectConfig(
                        root.resolve("api-repo").toString(), "origin/main", null, List.of())));
    when(config.load()).thenReturn(configured);
    state.putTask(
        "ABC-7",
        TaskState.builder(
                "api",
                root.resolve("data/tasks/ABC-7/worktrees/api").toString(),
                TaskStatus.IN_PROGRESS)
            .alias("a1")
            .repoRequest("api")
            .build());

    assertThatThrownBy(() -> worktrees.attach("ABC-7", "api", configured))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE));

    verify(worktreeCreation, never()).createWorktree(any(), any(), any(), any(), any());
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
    state.putTask("ABC-9", TaskState.builder("proj", "/first", TaskStatus.IN_PROGRESS).build());

    assertThatThrownBy(() ->
            worktrees.scratch(NewTask.unplacedBuilder("ABC-9").build(), ConfigFile.defaults()))
        .isInstanceOf(Refusal.class);
    verifyNoInteractions(setup);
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
        .removeWorktree(Path.of("/api"), root.resolve("data/tasks/ABC-9/worktrees/api"), "ABC-9");
    verify(worktreeDisposal, never()).removeWorktree(eq(Path.of("/web")), any(), any());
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
        .removeWorktree(Path.of("/api"), root.resolve("data/tasks/ABC-9/worktrees/api"), "ABC-9");
    verify(worktreeDisposal)
        .removeWorktree(Path.of("/web"), root.resolve("data/tasks/ABC-9/worktrees/web"), "ABC-9");
  }
}
