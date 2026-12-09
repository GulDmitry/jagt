package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployCheckTaskBuilder.deployCheckTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.Turn;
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

class DeployCheckJobTest {

  private static final DeployPipelines.Reading GREEN =
      new DeployPipelines.Reading(DeployPipelines.Kind.GREEN, "", "", "", List.of());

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

  @Test
  void asksNothingWhileTheFixOfFailedCheckIsUnderway() {
    state.putTask("ABC-42", deployCheckTask().withStatus(TaskStatus.IN_PROGRESS).build());

    job.runOn(state.tasks());

    Mockito.verify(relay, Mockito.never())
        .relay(
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(Step.class),
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(StepRelay.Delivery.class),
            ArgumentMatchers.any(SessionStanding.class));
    Mockito.verify(pipelines, Mockito.never())
        .read(ArgumentMatchers.anyString(), ArgumentMatchers.any());
    assertThat(state.task("ABC-42").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void asksNothingOfDeployedTaskWhoseDeployLeftNoCommit() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    job.runOn(state.tasks());

    Mockito.verify(relay, Mockito.never())
        .relay(
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(Step.class),
            ArgumentMatchers.anyString(),
            ArgumentMatchers.any(StepRelay.Delivery.class),
            ArgumentMatchers.any(SessionStanding.class));
  }

  @Test
  void readsNoPipelineAgainForDeployWhoseCheckWasAlreadyAsked() {
    TaskState deployed = deployCheckTask().build();
    state.putTask(
        "ABC-42",
        deployed.withWork(w ->
            w.withDeployment(
                Objects.requireNonNull(deployed.work().deployment())
                    .withAskedDigest(
                        Turn.digestOf("ABC-42 is deployed:\n- proj: 01234567 on dev")))));

    job.runOn(state.tasks());

    Mockito.verifyNoInteractions(relay);
    Mockito.verify(pipelines, Mockito.never())
        .read(ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  @Test
  void decidesDeployAskedAboutBeforeItsGreenReadWasRecorded() {
    TaskState deployed = deployCheckTask().build();
    state.putTask(
        "ABC-42",
        deployed.withWork(w ->
            w.withDeployment(
                Objects.requireNonNull(deployed.work().deployment())
                    .withAskedDigest(
                        Turn.digestOf("ABC-42 is deployed:\n- proj: 01234567 on dev")))));

    job.runOn(state.tasks());

    assertThat(
            Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                .undecided())
        .isFalse();
  }

  @Test
  void recordsNoGreenReadWhereTheFixLandedOnTheDeployBranchWhileThePipelineWasRead() {
    TaskState deployed = deployCheckTask().build();
    Deployment landed = Objects.requireNonNull(deployed.work().deployment());
    state.putTask("ABC-42", deployed);
    Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
        .thenAnswer(_ -> {
          state.putTask(
              "ABC-42",
              deployed.withWork(w ->
                  w.withDeployment(
                      landed.withTarget("proj", target -> target.withFix("fedcba9876543210")))));
          return GREEN;
        });

    job.runOn(state.tasks());

    assertThat(
            Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                .undecided())
        .isTrue();
  }

  @Nested
  class WhereTheDeployLanded {

    @BeforeEach
    void givenDeployedTask() {
      state.putTask("ABC-42", deployCheckTask().build());
    }

    @Test
    void recordsRedOnTheCodeThatTheHostListedAfterTheDeployStoodWithNone() {
      Mockito.when(stepStanding.standing("ABC-42")).thenReturn(SessionStanding.ABSENT);
      Mockito.when(
              relay.relay(
                  ArgumentMatchers.eq("ABC-42"),
                  ArgumentMatchers.eq(Step.DEPLOY),
                  ArgumentMatchers.anyString(),
                  ArgumentMatchers.eq(StepRelay.Delivery.CONTEXT),
                  ArgumentMatchers.any(SessionStanding.class)))
          .thenReturn(true);
      Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
          .thenReturn(
              new DeployPipelines.Reading(DeployPipelines.Kind.GREEN, "", "", "", List.of("proj")),
              new DeployPipelines.Reading(
                  DeployPipelines.Kind.RED,
                  "red pipeline on the deploy commit: proj 01234567",
                  "proj",
                  "https://git.example.invalid/p/7",
                  List.of()));
      job.runOn(state.tasks());

      job.runOn(state.tasks());

      assertThat(
              Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                  .heldByRedPipeline())
          .isTrue();
    }

    @Test
    void stopsTheTaskOnTheThirdReadRunningThatCannotListItsDeployPipeline() {
      Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
          .thenReturn(
              new DeployPipelines.Reading(
                  DeployPipelines.Kind.UNREAD,
                  "proj 01234567: pipeline unread, glab not logged in",
                  "proj",
                  "",
                  List.of()));
      job.runOn(state.tasks());
      job.runOn(state.tasks());

      job.runOn(state.tasks());

      assertThat(Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().stop()).trigger())
          .isEqualTo(TaskStop.Trigger.DEPLOY_UNREAD);
    }

    @Test
    void saysWhereItLandedOnceTheDeployPipelineIsGreen() {
      Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
          .thenReturn(GREEN);

      job.runOn(state.tasks());

      assertThat(state.task("ABC-42").orElseThrow().standing().message())
          .isEqualTo("deployed to dev");
    }

    @Test
    void asksNothingAndSaysItWaitsOnItsPipelineWhileTheDeployPipelineIsRunning() {
      Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
          .thenReturn(
              new DeployPipelines.Reading(
                  DeployPipelines.Kind.WAITING,
                  "proj 01234567: pipeline running",
                  "",
                  "",
                  List.of()));

      job.runOn(state.tasks());

      Mockito.verify(relay, Mockito.never())
          .relay(
              ArgumentMatchers.anyString(),
              ArgumentMatchers.any(Step.class),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.any(StepRelay.Delivery.class),
              ArgumentMatchers.any(SessionStanding.class));
      assertThat(state.task("ABC-42").orElseThrow().standing().message())
          .isEqualTo("deployed to dev — waiting on its pipeline: proj 01234567: pipeline running");
    }

    @Test
    void recordsRedOnTheCodeWithItsLineLandingNoStatusAndAsksNothing() {
      Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
          .thenReturn(
              new DeployPipelines.Reading(
                  DeployPipelines.Kind.RED,
                  "red pipeline on the deploy commit: proj 01234567",
                  "proj",
                  "https://git.example.invalid/p/7",
                  List.of()));

      job.runOn(state.tasks());

      TaskState handed = state.task("ABC-42").orElseThrow();
      assertThat(handed.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
      assertThat(Objects.requireNonNull(handed.work().deployment()).heldByRedPipeline()).isTrue();
      assertThat(handed.standing().message())
          .isEqualTo(
              "red pipeline on the deploy commit: proj 01234567 https://git.example.invalid/p/7");
      Mockito.verify(relay, Mockito.never())
          .relay(
              ArgumentMatchers.anyString(),
              ArgumentMatchers.any(Step.class),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.any(StepRelay.Delivery.class),
              ArgumentMatchers.any(SessionStanding.class));
    }

    @Nested
    class AndItsPipelineIsGreen {

      @BeforeEach
      void givenGreenPipelineAndNoSessionStanding() {
        Mockito.when(pipelines.read(ArgumentMatchers.eq("ABC-42"), ArgumentMatchers.any()))
            .thenReturn(GREEN);
        Mockito.when(stepStanding.standing("ABC-42")).thenReturn(SessionStanding.ABSENT);
      }

      @Test
      void asksDeployedTasksSessionToCheckItWhereItLandedOnceItsPipelineIsGreen() {
        job.runOn(state.tasks());

        Mockito.verify(relay)
            .relay(
                ArgumentMatchers.eq("ABC-42"),
                ArgumentMatchers.eq(Step.DEPLOY),
                ArgumentMatchers.contains("- proj: 01234567 on dev"),
                ArgumentMatchers.eq(StepRelay.Delivery.CONTEXT),
                ArgumentMatchers.any(SessionStanding.class));
      }

      @Test
      void namesAnEightCharacterCommitWhole() {
        state.putTask("ABC-42", deployCheckTask().withMerge("01234567").build());

        job.runOn(state.tasks());

        Mockito.verify(relay)
            .relay(
                ArgumentMatchers.eq("ABC-42"),
                ArgumentMatchers.eq(Step.DEPLOY),
                ArgumentMatchers.contains("- proj: 01234567 on dev"),
                ArgumentMatchers.eq(StepRelay.Delivery.CONTEXT),
                ArgumentMatchers.any(SessionStanding.class));
      }

      @Test
      void namesTheDeployBranchOfNoProjectTheConfigDoesNotHold() {
        Mockito.when(config.load()).thenReturn(ConfigFile.defaults());

        job.runOn(state.tasks());

        Mockito.verify(relay)
            .relay(
                ArgumentMatchers.eq("ABC-42"),
                ArgumentMatchers.eq(Step.DEPLOY),
                ArgumentMatchers.contains("- proj: 01234567 on its deploy branch"),
                ArgumentMatchers.eq(StepRelay.Delivery.CONTEXT),
                ArgumentMatchers.any(SessionStanding.class));
      }

      @Test
      void recordsTheDeployAskedOnceItsSessionWasHanded() {
        Mockito.when(
                relay.relay(
                    ArgumentMatchers.eq("ABC-42"),
                    ArgumentMatchers.eq(Step.DEPLOY),
                    ArgumentMatchers.anyString(),
                    ArgumentMatchers.eq(StepRelay.Delivery.CONTEXT),
                    ArgumentMatchers.any(SessionStanding.class)))
            .thenReturn(true);

        job.runOn(state.tasks());

        assertThat(
                Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                    .askedDigest())
            .isEqualTo(Turn.digestOf("ABC-42 is deployed:\n- proj: 01234567 on dev"));
      }

      @Test
      void recordsNoDeployAskedWhereTheSessionWasNotHanded() {
        job.runOn(state.tasks());

        assertThat(
                Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                    .askedDigest())
            .isNull();
      }

      @Test
      void decidesTheDeployOnceItsPipelineReadGreenWhetherOrNotItsSessionWasHanded() {
        job.runOn(state.tasks());

        assertThat(
                Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                    .undecided())
            .isFalse();
      }
    }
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
