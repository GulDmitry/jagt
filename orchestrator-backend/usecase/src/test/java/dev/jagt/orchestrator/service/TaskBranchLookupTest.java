package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.TaskStatus;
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

class TaskBranchLookupTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final FakeGitProcesses git = new FakeGitProcesses();
  private StateService state;
  private TaskBranchLookup branches;
  private ConfigFile apiWebDev;

  @BeforeEach
  void setUp() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    TestWorkspaceConfigBuilder workspace = new TestWorkspaceConfigBuilder(root);
    apiWebDev = workspace.apiWebDev();
    TaskWorktreeGit worktreeGit =
        new TestTaskWorktreeGitBuilder(
                git,
                mock(RepositoryReads.class),
                mock(WorktreeCreation.class),
                mock(WorktreeDisposal.class))
            .build();
    branches = new TestBranchLookupBuilder(config, state, worktreeGit).build();
  }

  @Test
  void stepsOverWrittenNameLiveTaskAlreadyTookRatherThanRefusingIt() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    state.putTask(
        "split-the-mailer", aliasedTask("proj", "/first", TaskStatus.IN_PROGRESS).build());

    assertThat(branches.freeTaskName("split-the-mailer", List.of("proj")))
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

    assertThat(branches.strategyForExisting("ABC-1", "api")).isEqualTo(expected);
  }

  @Test
  void findsTheProjectHoldingBranchOfTheTaskAmongEveryConfiguredProjectWhenNoneIsNamed() {
    when(config.load()).thenReturn(apiWebDev);
    git.answer(Path.of("/web"), "git rev-parse --verify --quiet refs/heads/ABC-1", 0, "");

    assertThat(branches.existingBranchProject("ABC-1", null)).isEqualTo("web");
  }

  @Test
  void asksOnlyTheProjectsItWasGivenWhereTheBranchLivesInAnother() {
    when(config.load()).thenReturn(apiWebDev);
    git.answer(Path.of("/web"), "git rev-parse --verify --quiet refs/heads/ABC-1", 0, "");

    assertThat(branches.existingBranchProject("ABC-1", List.of("api"))).isNull();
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

    assertThat(branches.freeTaskName("mailer", List.of("proj"))).isEqualTo("mailer-20");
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

    assertThatThrownBy(() -> branches.freeTaskName("mailer", List.of("proj")))
        .isInstanceOf(Refusal.class)
        .hasMessage("20 tasks are already called 'mailer' — open the line with different words");
  }
}
