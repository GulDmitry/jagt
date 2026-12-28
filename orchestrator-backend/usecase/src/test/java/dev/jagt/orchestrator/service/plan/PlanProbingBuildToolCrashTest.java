package dev.jagt.orchestrator.service.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.service.gate.ToolGate;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanProbingBuildToolCrashTest {

  private final Processes processes = mock(Processes.class);
  private final PlanProbing probing =
      new PlanProbing(processes, new ToolGate(List.of()), mock(WorktreeContainers.class), 8290);
  private final List<Probe> gradleTest =
      List.of(Probe.specified(Probe.Kind.COMMAND, List.of("./gradlew", "test"), 0));

  @Test
  void passesCommandWhereTheBuildToolCrashedOnItsOwnFilesAndItsSecondRunPassed(
      @TempDir Path worktree) {
    when(processes.run(eq(worktree), any(), anyMap(), eq(List.of("./gradlew", "test"))))
        .thenReturn(
            new Processes.Result(
                1, "", "> java.nio.file.NoSuchFileException: /wt/build/test-results/x.bin"))
        .thenReturn(new Processes.Result(0, "BUILD SUCCESSFUL", ""));

    List<Probe> probed = probing.probed("ABC-42", worktree, Remote.ORIGIN, gradleTest);

    assertThat(probed).singleElement().extracting(Probe::passed).isEqualTo(true);
  }

  @Test
  void failsCommandAfterTwoRunsWhereTheBuildToolCrashedBothTimes(@TempDir Path worktree) {
    when(processes.run(eq(worktree), any(), anyMap(), eq(List.of("./gradlew", "test"))))
        .thenReturn(
            new Processes.Result(
                1, "", "> java.nio.file.NoSuchFileException: /wt/build/test-results/x.bin"));

    List<Probe> probed = probing.probed("ABC-42", worktree, Remote.ORIGIN, gradleTest);

    assertThat(probed).singleElement().extracting(Probe::failed).isEqualTo(true);
    verify(processes, times(2)).run(eq(worktree), any(), anyMap(), any());
  }

  @Test
  void runsCommandOnceWhereOneTestFailedBesideTheException(@TempDir Path worktree) {
    when(processes.run(eq(worktree), any(), anyMap(), eq(List.of("./gradlew", "test"))))
        .thenReturn(
            new Processes.Result(
                1,
                "PayTest > refuses() FAILED\n java.io.IOException: no route",
                "> There were failing tests"));

    probing.probed("ABC-42", worktree, Remote.ORIGIN, gradleTest);

    verify(processes, times(1)).run(eq(worktree), any(), anyMap(), any());
  }
}
