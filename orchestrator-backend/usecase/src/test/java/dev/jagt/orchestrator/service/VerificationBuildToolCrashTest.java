package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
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
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VerificationBuildToolCrashTest {

  private final ConfigService config = mock(ConfigService.class);
  private final Processes processes = mock(Processes.class);
  private final Verification verification =
      new Verification(
          config,
          new VerifyCommand(processes, new dev.jagt.orchestrator.testing.FakeClock()),
          new PlanProbing(processes, new ToolGate(List.of()), mock(WorktreeContainers.class), 8290),
          mock(WorktreeChanges.class),
          mock(WorktreeDiffs.class));
  private final TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build();

  @BeforeEach
  void projectVerifiedByItsTestCommand() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "proj",
                        TestProjectConfigBuilder.projectConfig()
                            .withVerifyCommand(List.of("./gradlew", "test"))
                            .build())));
  }

  @Test
  void reportsNoFailureWhereTheBuildToolCrashedOnItsOwnFilesAndItsSecondRunPassed() {
    when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("./gradlew", "test"))))
        .thenReturn(
            new Processes.Result(
                1, "", "> java.nio.file.NoSuchFileException: /wt/build/test-results/x.bin"))
        .thenReturn(new Processes.Result(0, "BUILD SUCCESSFUL", ""));

    List<String> failure = verification.failures(task, () -> {});

    assertThat(failure).isEmpty();
  }

  @Test
  void reportsTheToolErrorAfterTwoRunsWhereTheBuildToolCrashedBothTimes() {
    when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("./gradlew", "test"))))
        .thenReturn(
            new Processes.Result(
                1, "", "> java.nio.file.NoSuchFileException: /wt/build/test-results/x.bin"));

    List<String> failure = verification.failures(task, () -> {});

    assertThat(failure).singleElement().asString().contains("NoSuchFileException");
    verify(processes, times(2)).run(eq(Path.of("/wt")), any(), any());
  }

  @Test
  void runsTheCommandOnceWhereOneTestFailed() {
    when(processes.run(eq(Path.of("/wt")), any(), eq(List.of("./gradlew", "test"))))
        .thenReturn(new Processes.Result(1, "PayTest > refuses() FAILED", "tests completed"));

    verification.failures(task, () -> {});

    verify(processes, times(1)).run(eq(Path.of("/wt")), any(), any());
  }
}
