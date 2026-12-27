package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.relay.InstructedStarts;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Setup.Dependencies;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskProvisioningApprovedDesignTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final NewTaskWorktrees worktrees = mock(NewTaskWorktrees.class);
  private StateService state;
  private TaskProvisioning provisioning;

  @BeforeEach
  void setUp() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    provisioning =
        new TaskProvisioning(
            config, state, worktrees, mock(InstructedStarts.class), new FakeClock());
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "proj",
                        TestProjectConfigBuilder.projectConfig()
                            .withSetup(
                                new ProjectConfig.Setup(
                                    List.of(),
                                    null,
                                    List.of(),
                                    List.of(),
                                    "design-approved",
                                    Dependencies.NONE,
                                    List.of(),
                                    null))
                            .build())));
    when(worktrees.cut(any(), any(), any())).thenReturn(List.of(TestNewRepoBuilder.proj().build()));
  }

  @Test
  void leavesThePlanGateOpenWhenTicketLabelMatchesTheProjectsApprovedDesign() {
    OriginContext.as(
        ActionOrigin.TRACKER,
        () ->
            provisioning.initializeTask(
                NewTask.builder("ABC-42", "proj")
                    .mode("auto")
                    .labels(List.of("backend", "design-approved"))
                    .build()));

    assertThat(state.task("ABC-42").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
  }

  @Test
  void closesThePlanGateWhenNoTicketLabelMatchesTheProjectsApprovedDesignInFull() {
    OriginContext.as(
        ActionOrigin.TRACKER,
        () ->
            provisioning.initializeTask(
                NewTask.builder("ABC-42", "proj")
                    .mode("auto")
                    .labels(List.of("backend", "design-approved-later"))
                    .build()));

    assertThat(state.task("ABC-42").orElseThrow().gate().planGate()).isEqualTo(PlanGate.CLOSED);
  }
}
