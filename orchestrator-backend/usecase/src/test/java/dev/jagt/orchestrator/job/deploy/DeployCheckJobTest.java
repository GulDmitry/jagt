package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployCheckTaskBuilder.deployCheckTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class DeployCheckJobTest {

  @TempDir private Path root;
  private DeployCheckWorldModel world;

  @BeforeEach
  void givenProjectConfiguredOverAnEmptyState() {
    world = DeployCheckWorldModel.of(root);
  }

  @Test
  void asksNothingWhileTheFixOfFailedCheckIsUnderway() {
    world.state().putTask("ABC-42", deployCheckTask().withStatus(TaskStatus.IN_PROGRESS).build());

    world.runJob();

    world.verifyNothingRelayed();
    Mockito.verify(world.pipelines(), Mockito.never())
        .read(ArgumentMatchers.anyString(), ArgumentMatchers.any());
    assertThat(world.state().task("ABC-42").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void asksNothingOfDeployedTaskWhoseDeployLeftNoCommit() {
    world
        .state()
        .putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    world.runJob();

    world.verifyNothingRelayed();
  }

  @Test
  void readsNoPipelineAgainForDeployWhoseCheckWasAlreadyAsked() {
    TaskState deployed = deployCheckTask().build();
    world
        .state()
        .putTask(
            "ABC-42",
            deployed.withWork(w ->
                w.withDeployment(
                    Objects.requireNonNull(deployed.work().deployment())
                        .withAskedDigest(
                            Turn.digestOf("ABC-42 is deployed:\n- proj: 01234567 on dev")))));

    world.runJob();

    Mockito.verifyNoInteractions(world.relay());
    Mockito.verify(world.pipelines(), Mockito.never())
        .read(ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  @Test
  void decidesDeployAskedAboutBeforeItsGreenReadWasRecorded() {
    TaskState deployed = deployCheckTask().build();
    world
        .state()
        .putTask(
            "ABC-42",
            deployed.withWork(w ->
                w.withDeployment(
                    Objects.requireNonNull(deployed.work().deployment())
                        .withAskedDigest(
                            Turn.digestOf("ABC-42 is deployed:\n- proj: 01234567 on dev")))));

    world.runJob();

    assertThat(world.deployment().undecided()).isFalse();
  }

  @Test
  void recordsNoGreenReadWhereTheFixLandedOnTheDeployBranchWhileThePipelineWasRead() {
    TaskState deployed = deployCheckTask().build();
    Deployment landed = Objects.requireNonNull(deployed.work().deployment());
    TaskState fixed =
        deployed.withWork(w ->
            w.withDeployment(
                landed.withTarget("proj", target -> target.withFix("fedcba9876543210"))));
    world.state().putTask("ABC-42", deployed);
    Mockito.when(world.pipelines().read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
        .thenAnswer(_ -> {
          world.state().putTask("ABC-42", fixed);
          return world.green();
        });

    world.runJob();

    assertThat(world.deployment().undecided()).isTrue();
  }
}
