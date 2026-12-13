package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployCheckTaskBuilder.deployCheckTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DeployCheckJobUnreadTest {

  @TempDir private Path root;
  private DeployCheckWorldModel world;

  @BeforeEach
  void givenProjectConfiguredOverAnEmptyState() {
    world = DeployCheckWorldModel.of(root);
  }

  @Nested
  class WhereAnUnreadReadWasCounted {

    @BeforeEach
    void givenDeployedTaskWhoseLastReadWasUnread() {
      world.state().putTask("ABC-42", deployCheckTask().withUnread(true).build());
    }

    @Test
    void stopsNoTaskAndKeepsItsUnreadCountWhileJagtCannotReachTheHost() {
      TaskState once = deployCheckTask().withUnread(true).build();
      world
          .state()
          .putTask(
              "ABC-42",
              once.withWork(w ->
                  w.withDeployment(
                      Objects.requireNonNull(once.work().deployment())
                          .withTarget("proj", target -> target.withUnread(true)))));
      world.pipelineReads(
          new DeployPipelines.Reading(
              DeployPipelines.Kind.UNREACHED,
              "proj 01234567: pipeline unreached, glab not logged in",
              "proj",
              "",
              List.of()));
      world.runJob();
      world.runJob();

      world.runJob();

      TaskState task = world.state().task("ABC-42").orElseThrow();
      assertThat(task.work().stopped()).isFalse();
      assertThat(
              Objects.requireNonNull(task.work().deployment()).targets().getFirst().unreadReads())
          .isEqualTo(2);
    }

    @Test
    void forgetsTheUnreadReadsOnceReadListsThePipeline() {
      world.pipelineReads(world.running());

      world.runJob();

      assertThat(world.deployment().targets().getFirst().unreadReads()).isZero();
    }

    @Nested
    class AndTheDeployIsStoppedForIt {

      @BeforeEach
      void givenUnreadDeployStop() {
        TaskState unread = world.state().task("ABC-42").orElseThrow();
        world
            .state()
            .putTask(
                "ABC-42",
                unread.withWork(w ->
                    w.withStop(
                        new TaskStop(
                            TaskStop.Trigger.DEPLOY_UNREAD,
                            1_000,
                            "3 reads running could not list it"))));
      }

      @Test
      void endsTheUnreadDeployStopOnTheFirstReadThatListsThePipeline() {
        world.pipelineReads(world.running());

        world.runJob();

        assertThat(world.state().task("ABC-42").orElseThrow().work().stopped()).isFalse();
      }

      @ParameterizedTest
      @CsvSource(
          delimiter = '|',
          value = {
            "UNREAD|proj 01234567: pipeline unread, glab not logged in",
            "UNREACHED|proj 01234567: pipeline unreached, glab not logged in"
          })
      void keepsTheUnreadDeployStopWhileTheReadCannotListThePipelineOrReachTheHost(
          DeployPipelines.Kind kind, String summary) {
        world.pipelineReads(new DeployPipelines.Reading(kind, summary, "proj", "", List.of()));

        world.runJob();

        assertThat(world.state().task("ABC-42").orElseThrow().work().stopped()).isTrue();
      }
    }
  }
}
