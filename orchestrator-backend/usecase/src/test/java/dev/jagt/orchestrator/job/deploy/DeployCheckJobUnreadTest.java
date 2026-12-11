package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployCheckTaskBuilder.deployCheckTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class DeployCheckJobUnreadTest {

  private final ConfigService config = Mockito.mock(ConfigService.class);
  private final StepRelay relay = Mockito.mock(StepRelay.class);
  private final StepStanding stepStanding = Mockito.mock(StepStanding.class);
  private final DeployPipelines pipelines = Mockito.mock(DeployPipelines.class);

  @TempDir private Path root;

  private StateService state;
  private DeployCheckJob job;

  @BeforeEach
  void givenProjectConfiguredOverAnEmptyState() {
    state = stateService().withRoot(root).build();
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("proj", new ProjectConfig("/repo", "origin/main", "dev", List.of()))));
    job =
        TestDeployCheckJobBuilder.deployCheckJob()
            .withRoot(root)
            .build(state, config, new StepDoors(relay, stepStanding), pipelines);
  }

  @Nested
  class WhereAnUnreadReadWasCounted {

    @BeforeEach
    void givenDeployedTaskWhoseLastReadWasUnread() {
      state.putTask("ABC-42", deployCheckTask().withUnread(true).build());
    }

    @Test
    void stopsNoTaskAndKeepsItsUnreadCountWhileJagtCannotReachTheHost() {
      TaskState once = deployCheckTask().withUnread(true).build();
      state.putTask(
          "ABC-42",
          once.withWork(w ->
              w.withDeployment(
                  Objects.requireNonNull(once.work().deployment())
                      .withTarget("proj", target -> target.withUnread(true)))));
      Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
          .thenReturn(
              new DeployPipelines.Reading(
                  DeployPipelines.Kind.UNREACHED,
                  "proj 01234567: pipeline unreached, glab not logged in",
                  "proj",
                  "",
                  List.of()));
      job.runOn(state.tasks());
      job.runOn(state.tasks());

      job.runOn(state.tasks());

      TaskState task = state.task("ABC-42").orElseThrow();
      assertThat(task.work().stopped()).isFalse();
      assertThat(
              Objects.requireNonNull(task.work().deployment()).targets().getFirst().unreadReads())
          .isEqualTo(2);
    }

    @Test
    void forgetsTheUnreadReadsOnceReadListsThePipeline() {
      Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
          .thenReturn(
              new DeployPipelines.Reading(
                  DeployPipelines.Kind.WAITING,
                  "proj 01234567: pipeline running",
                  "",
                  "",
                  List.of()));

      job.runOn(state.tasks());

      assertThat(
              Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                  .targets()
                  .getFirst()
                  .unreadReads())
          .isZero();
    }

    @Nested
    class AndTheDeployIsStoppedForIt {

      @BeforeEach
      void givenUnreadDeployStop() {
        TaskState unread = state.task("ABC-42").orElseThrow();
        state.putTask(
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
        Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
            .thenReturn(
                new DeployPipelines.Reading(
                    DeployPipelines.Kind.WAITING,
                    "proj 01234567: pipeline running",
                    "",
                    "",
                    List.of()));

        job.runOn(state.tasks());

        assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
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
        Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
            .thenReturn(new DeployPipelines.Reading(kind, summary, "proj", "", List.of()));

        job.runOn(state.tasks());

        assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isTrue();
      }
    }
  }
}
