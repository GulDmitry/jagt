package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class UnattendedLoopTest {

  private static final List<Path> UNATTENDED =
      List.of(
          Path.of(
              "usecase/src/main/java/dev/jagt/orchestrator/service/review/ReviewSweepService.java"),
          Path.of("usecase/src/main/java/dev/jagt/orchestrator/service/round/RoundReading.java"),
          Path.of("usecase/src/main/java/dev/jagt/orchestrator/service/round/RoundRecord.java"),
          Path.of("usecase/src/main/java/dev/jagt/orchestrator/service/round/RoundOutcome.java"),
          Path.of("usecase/src/main/java/dev/jagt/orchestrator/service/round/RoundBrief.java"),
          Path.of(
              "usecase/src/main/java/dev/jagt/orchestrator/job/review/AutoReviewScheduler.java"));

  @Test
  void theSweepNobodyAskedForHoldsNoCollaboratorThatShipsDeploysOrPushes() {
    List<String> writers =
        List.of(
            "GitCommands",
            "WorktreeCreation",
            "WorktreeDisposal",
            "WorktreeRemoval",
            "DeployLeftovers",
            "GitDeploy",
            "DiffCheckouts",
            "CommandService",
            "FlowEngine",
            "Capabilities",
            "ShipService",
            "DeployService",
            "RevertService",
            "TaskProvisioning",
            "NewTaskWorktrees",
            "RepoAttach",
            "TaskLauncher",
            "TaskLaunches",
            "ResumeRegistration",
            "TaskRetirement");

    assertThat(
            UNATTENDED.stream()
                .filter(path ->
                    writers.stream()
                        .anyMatch(writer ->
                            SourceRoots.read(path).contains("private final " + writer + " ")))
                .map(Path::getFileName))
        .isEmpty();
  }

  @Test
  void theSweepNobodyAskedForMovesNoTaskAlongItsFlow() {
    assertThat(
            UNATTENDED.stream()
                .filter(path -> SourceRoots.read(path).contains("withStatus"))
                .map(Path::getFileName))
        .isEmpty();
  }

  @Test
  void readsEveryFileItClaimsToCheck() {
    assertThat(UNATTENDED)
        .allSatisfy(path ->
            assertThat(Files.isRegularFile(path)).describedAs("source file %s", path).isTrue());
  }
}
