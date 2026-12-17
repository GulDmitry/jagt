package dev.jagt.orchestrator.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.capability.done.TaskRetirement;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TaskProvisioning;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.launch.NewTask;
import java.nio.file.Path;
import java.util.Objects;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@E2eFlow
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TaskFlowMatrixTest {

  @TempDir private static Path workspace;

  private final TaskProvisioning provisioning;
  private final TaskRetirement retirement;
  private final StateService stateService;
  private final OrchestratorPaths paths;
  private final TmuxProperties properties;

  @DynamicPropertySource
  static void orchestratorLivesInTheTempWorkspace(DynamicPropertyRegistry registry) {
    FlowWorldModel.livesIn(registry, workspace);
  }

  @Autowired
  TaskFlowMatrixTest(
      TaskProvisioning provisioning,
      TaskRetirement retirement,
      StateService stateService,
      OrchestratorPaths paths,
      TmuxProperties properties) {
    this.provisioning = provisioning;
    this.retirement = retirement;
    this.stateService = stateService;
    this.paths = paths;
    this.properties = properties;
  }

  @BeforeAll
  static void createTheThrowawayOutsideWorld() throws Exception {
    FlowWorldModel.createThrowawayWorld(workspace, false);
  }

  @BeforeEach
  void startFromNoneOfThisRunsSessions() {
    TmuxWorldModel.killTmuxSessions(Objects.requireNonNull(properties.command()));
  }

  @AfterEach
  void leaveNothingBehindForTheNextCombinationEvenOneThatFailedEarly() {
    RepositoryWorldModel.forgetTask(
        workspace.resolve("proj"), workspace.resolve("root/tasks/ABC-1/worktrees/proj"), "ABC-1");
    TmuxWorldModel.killTmuxSessions(Objects.requireNonNull(properties.command()));
    stateService.removeTask("ABC-1");
  }

  @ParameterizedTest(name = "[{index}] {0}")
  @MethodSource("dev.jagt.orchestrator.e2e.TaskFlowCase#matrix")
  void taskIsCreatedProvisionedAndThenTornDownLeavingOnlyItsBranch(TaskFlowCase flowCase)
      throws Exception {
    ConfigWorldModel.writeConfig(paths.configFile(), workspace.resolve("proj"), flowCase);
    Path worktree = workspace.resolve("root/tasks/ABC-1/worktrees/proj");

    String created =
        provisioning.initializeTask(
            NewTask.builder("ABC-1", "proj")
                .instructions("Fix the widget")
                .title("Widget layout is off")
                .build());

    assertThat(created).contains("ABC-1 is a1", "agent running on ABC-1");
    assertThat(worktree.resolve(AgentFiles.KNOWLEDGE_FILE)).exists();
    assertThat(worktree.resolve("task_context.md")).exists();
    assertThat(worktree.resolve("mcp_client.js")).doesNotExist();
    assertThat(worktree.resolve(".mcp.json")).doesNotExist();
    assertThat(worktree.resolve(".claude")).doesNotExist();
    assertThat(TmuxWorldModel.tmuxSessions(Objects.requireNonNull(properties.command())))
        .containsExactly(flowCase.agentSession());
    assertThat(stateService.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.NEW);
    assertThat(stateService.task("ABC-1").orElseThrow().round().autoReview())
        .isEqualTo(flowCase.autoReview());
    assertThat(RepositoryWorldModel.git(workspace.resolve("proj"), "branch", "--list", "ABC-1"))
        .contains("ABC-1");

    retirement.retire("ABC-1");

    assertThat(worktree).doesNotExist();
    assertThat(stateService.task("ABC-1")).isEmpty();
    assertThat(RepositoryWorldModel.git(workspace.resolve("proj"), "branch", "--list", "ABC-1"))
        .contains("ABC-1");
  }
}
