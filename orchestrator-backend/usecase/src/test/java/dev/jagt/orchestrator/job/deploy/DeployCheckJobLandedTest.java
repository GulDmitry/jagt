package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployCheckTaskBuilder.deployCheckTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class DeployCheckJobLandedTest {

  @TempDir private Path root;
  private DeployCheckWorldModel world;

  @BeforeEach
  void givenProjectConfiguredOverAnEmptyState() {
    world = DeployCheckWorldModel.of(root);
  }

  @Nested
  class WhereTheDeployLanded {

    @BeforeEach
    void givenDeployedTask() {
      world.state().putTask("ABC-42", deployCheckTask().build());
    }

    @Test
    void recordsRedOnTheCodeThatTheHostListedAfterTheDeployStoodWithNone() {
      Mockito.when(world.stepStanding().standing("ABC-42")).thenReturn(SessionStanding.ABSENT);
      world.sessionAcceptsDeploy();
      world.pipelineReads(
          new DeployPipelines.Reading(DeployPipelines.Kind.GREEN, "", "", "", List.of("proj")),
          new DeployPipelines.Reading(
              DeployPipelines.Kind.RED,
              "red pipeline on the deploy commit: proj 01234567",
              "proj",
              "https://git.example.invalid/p/7",
              List.of()));
      world.runJob();

      world.runJob();

      assertThat(world.deployment().heldByRedPipeline()).isTrue();
    }

    @Test
    void stopsTheTaskOnTheThirdReadRunningThatCannotListItsDeployPipeline() {
      world.pipelineReads(
          new DeployPipelines.Reading(
              DeployPipelines.Kind.UNREAD,
              "proj 01234567: pipeline unread, glab not logged in",
              "proj",
              "",
              List.of()));
      world.runJob();
      world.runJob();

      world.runJob();

      assertThat(
              Objects.requireNonNull(world.state().task("ABC-42").orElseThrow().work().stop())
                  .trigger())
          .isEqualTo(TaskStop.Trigger.DEPLOY_UNREAD);
    }

    @Test
    void saysWhereItLandedOnceTheDeployPipelineIsGreen() {
      world.pipelineReads(world.green());

      world.runJob();

      assertThat(world.state().task("ABC-42").orElseThrow().standing().message())
          .isEqualTo("deployed to dev");
    }

    @Test
    void asksNothingAndSaysItWaitsOnItsPipelineWhileTheDeployPipelineIsRunning() {
      world.pipelineReads(world.running());

      world.runJob();

      world.verifyNothingRelayed();
      assertThat(world.state().task("ABC-42").orElseThrow().standing().message())
          .isEqualTo("deployed to dev — waiting on its pipeline: proj 01234567: pipeline running");
    }

    @Test
    void recordsRedOnTheCodeWithItsLineLandingNoStatusAndAsksNothing() {
      world.pipelineReads(
          new DeployPipelines.Reading(
              DeployPipelines.Kind.RED,
              "red pipeline on the deploy commit: proj 01234567",
              "proj",
              "https://git.example.invalid/p/7",
              List.of()));

      world.runJob();

      TaskState handed = world.state().task("ABC-42").orElseThrow();
      assertThat(handed.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
      assertThat(Objects.requireNonNull(handed.work().deployment()).heldByRedPipeline()).isTrue();
      assertThat(handed.standing().message())
          .isEqualTo(
              "red pipeline on the deploy commit: proj 01234567 https://git.example.invalid/p/7");
      world.verifyNothingRelayed();
    }

    @Nested
    class AndItsPipelineIsGreen {

      @BeforeEach
      void givenGreenPipelineAndNoSessionStanding() {
        world.pipelineReads(world.green());
        Mockito.when(world.stepStanding().standing("ABC-42")).thenReturn(SessionStanding.ABSENT);
      }

      @Test
      void asksDeployedTasksSessionToCheckItWhereItLandedOnceItsPipelineIsGreen() {
        world.runJob();

        world.verifyDeployRelayed("- proj: 01234567 on dev");
      }

      @Test
      void namesAnEightCharacterCommitWhole() {
        world.state().putTask("ABC-42", deployCheckTask().withMerge("01234567").build());

        world.runJob();

        world.verifyDeployRelayed("- proj: 01234567 on dev");
      }

      @Test
      void namesTheDeployBranchOfNoProjectTheConfigDoesNotHold() {
        Mockito.when(world.config().load()).thenReturn(ConfigFile.defaults());

        world.runJob();

        world.verifyDeployRelayed("- proj: 01234567 on its deploy branch");
      }

      @Test
      void recordsTheDeployAskedOnceItsSessionWasHanded() {
        world.sessionAcceptsDeploy();

        world.runJob();

        assertThat(world.deployment().askedDigest())
            .isEqualTo(Turn.digestOf("ABC-42 is deployed:\n- proj: 01234567 on dev"));
      }

      @Test
      void recordsNoDeployAskedWhereTheSessionWasNotHanded() {
        world.runJob();

        assertThat(world.deployment().askedDigest()).isNull();
      }

      @Test
      void decidesTheDeployOnceItsPipelineReadGreenWhetherOrNotItsSessionWasHanded() {
        world.runJob();

        assertThat(world.deployment().undecided()).isFalse();
      }
    }
  }
}
