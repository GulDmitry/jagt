package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.service.gate.ToolGate;
import dev.jagt.orchestrator.service.plan.PlanProbing;
import dev.jagt.orchestrator.service.report.handback.VerifyCommand;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class VerificationRunsTest {

  private final ConfigService config = mock(ConfigService.class);
  private final Processes processes = mock(Processes.class);
  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final Verification verification =
      new Verification(
          config,
          new VerifyCommand(processes, new dev.jagt.orchestrator.testing.FakeClock()),
          new PlanProbing(processes, new ToolGate(List.of()), mock(WorktreeContainers.class), 8290),
          changes,
          mock(WorktreeDiffs.class));
  private final TaskState twoRepos =
      TaskStateBuilder.of(null, null, TaskStatus.VERIFYING)
          .repos(List.of(TaskRepo.of("proj", "/wt"), TaskRepo.of("web", "/wt-web")))
          .build();

  @Test
  void runsWhereOneRepositoryProjectNamesVerifyCommand() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "proj",
                        TestProjectConfigBuilder.projectConfig().build(),
                        "web",
                        TestProjectConfigBuilder.projectConfig()
                            .withPath("/web")
                            .withVerifyCommand(List.of("npm", "test"))
                            .build())));

    assertThat(verification.runs(twoRepos)).isTrue();
  }

  @Test
  void runsNothingWhereNoRepositoryProjectNamesVerifyCommand() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "proj",
                        TestProjectConfigBuilder.projectConfig().build(),
                        "web",
                        TestProjectConfigBuilder.projectConfig().withPath("/web").build())));

    assertThat(verification.runs(twoRepos)).isFalse();
  }

  @Test
  void runsNothingWhereTheConfigurationNoLongerNamesTheProject() {
    when(config.load()).thenReturn(ConfigFile.defaults().withProjects(Map.of()));

    assertThat(verification.runs(twoRepos)).isFalse();
  }

  @Test
  void keysTheRunOnceGitReadTheTree() {
    when(changes.state(twoRepos)).thenReturn(Optional.of("tree"));

    assertThat(verification.key(twoRepos)).get().asString().isNotBlank();
  }

  @Test
  void keysNothingWhereGitCouldNotReadTheTree() {
    when(changes.state(twoRepos)).thenReturn(Optional.empty());

    assertThat(verification.key(twoRepos)).isEmpty();
  }
}
