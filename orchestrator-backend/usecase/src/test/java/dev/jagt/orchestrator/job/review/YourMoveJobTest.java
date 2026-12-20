package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class YourMoveJobTest {

  @TempDir private Path root;

  private StateService state;
  private Notifications notifications;
  private WorktreeChanges worktreeChanges;
  private ConfigService configService;
  private FakeClock clock;
  private YourMoveJob job;

  @BeforeEach
  void youWatchingAnEmptyState() throws IOException {
    state = stateService().withRoot(root).build();
    notifications = mock(Notifications.class);
    worktreeChanges = mock(WorktreeChanges.class);
    configService = mock(ConfigService.class);
    clock = new FakeClock();
    TestYourMoveJobBuilder moves = yourMoveJob();
    when(configService.load()).thenReturn(moves.config());
    job = moves.build(state, notifications, worktreeChanges, configService, clock);
  }

  @Test
  void tapsYouWhenSessionHandsRoundBackAndNoMasterReadsIt() {
    state.putTask("ABC-1", yourMoveTask().build());
    job.run();
    state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications)
        .send(
            argThat(
                sent -> "ABC-1".equals(sent.taskId()) && "review_pending".equals(sent.title())));
  }

  @Test
  void tapsYouWhenSessionStopsToAskWithoutLeavingTheStatusItWorkedIn() {
    state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withMessage("which uniqueness rule")
            .withReport(AgentReport.QUESTION)
            .build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications).send(argThat(sent -> "needs input".equals(sent.title())));
  }

  @ParameterizedTest
  @CsvSource({"40, 1", "61, 2"})
  void tapsYouAgainOnlyOnceQuestionHasStayedOpenAnHourSinceTheTap(int minutes, int taps) {
    state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withMessage("which uniqueness rule")
            .withReport(AgentReport.QUESTION)
            .build());
    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    clock.advance(Duration.ofMinutes(minutes));
    job.run();

    verify(notifications, times(taps)).send(any());
  }

  @ParameterizedTest
  @CsvSource({"PLAN_PENDING, 2", "REVIEW_PENDING, 1"})
  void tapsYouAgainOnlyForPlanOrQuestionOpenAnHour(TaskStatus status, int taps) {
    state.putTask("ABC-1", yourMoveTask().build());
    job.run();
    state.putTask("ABC-1", yourMoveTask().withStatus(status).build());
    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    clock.advance(Duration.ofMinutes(61));
    job.run();

    verify(notifications, times(taps)).send(any());
  }

  @Test
  void tapsYouOnceForMoveSeenOnManyTicks() {
    state.putTask("ABC-1", yourMoveTask().build());
    job.run();
    state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();
    job.run();
    job.run();

    verify(notifications, times(1)).send(any());
    verify(notifications).send(argThat(sent -> "ABC-1".equals(sent.taskId())));
  }

  @Test
  void staysQuietOnKeepAliveWhileTheSessionWorks() {
    state.putTask("ABC-1", yourMoveTask().withMessage("step 1").build());
    job.run();
    state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  void staysQuietAboutTaskAlreadyYoursWhenJagtStartsUp() {
    state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  void staysQuietAboutTaskThatLeftAndCameBackAlreadyYours() {
    state.putTask("ABC-1", yourMoveTask().build());
    job.run();
    state.removeTask("ABC-1");
    job.run();
    state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verifyNoInteractions(notifications);
  }

  @Test
  void tapsYouWhenTheReviewApprovesTheRound() {
    state.putTask(
        "ABC-1", yourMoveTask().withStatus(TaskStatus.CI_POLLING).withMrUrl("http://mr/1").build());
    job.run();
    state.putTask(
        "ABC-1",
        yourMoveTask()
            .withStatus(TaskStatus.APPROVED)
            .withMrUrl("http://mr/1")
            .withPipelineStatus("success")
            .build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications)
        .send(argThat(sent -> "ABC-1".equals(sent.taskId()) && sent.body().contains("approved")));
  }

  @Test
  void tapsYouWhenTheChecksFailedAndTheRoundIsYoursToRelay() {
    state.putTask(
        "ABC-1", yourMoveTask().withStatus(TaskStatus.CI_POLLING).withMrUrl("http://mr/1").build());
    job.run();
    state.putTask(
        "ABC-1", yourMoveTask().withStatus(TaskStatus.CI_FAILED).withMrUrl("http://mr/1").build());

    job.run();
    clock.advance(Duration.ofSeconds(10));
    job.run();

    verify(notifications).send(argThat(sent -> "ci_failed".equals(sent.title())));
  }

  @Nested
  class KeptPlans {

    @BeforeEach
    void youWatchingAnEmptyState() throws IOException {
      TestYourMoveJobBuilder moves = yourMoveJob().withMode("act").withMine(List.of("plan"));
      when(configService.load()).thenReturn(moves.config());
      job = moves.build(state, notifications, worktreeChanges, configService, clock);
    }

    @Test
    void staysQuietWhileTheMasterReadsPlan() {
      state.putTask("ABC-1", yourMoveTask().build());
      job.run();
      state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.PLAN_PENDING).build());

      job.run();
      clock.advance(Duration.ofSeconds(10));
      job.run();

      verifyNoInteractions(notifications);
    }

    @Test
    void staysQuietWhenTheMasterAnswersQuestionBeforeItSettles() {
      state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());
      job.run();
      state.putTask(
          "ABC-1",
          yourMoveTask()
              .withMessage("which uniqueness rule")
              .withReport(AgentReport.QUESTION)
              .build());
      job.run();
      clock.advance(Duration.ofSeconds(1));
      state.putTask("ABC-1", yourMoveTask().withMessage("master answered the question").build());
      job.run();
      clock.advance(Duration.ofSeconds(10));
      job.run();

      verifyNoInteractions(notifications);
    }

    @Test
    void staysQuietWhileTheMasterAnswersQuestionThatOutlivesTheSettle() {
      state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());
      job.run();
      state.putTask(
          "ABC-1",
          yourMoveTask()
              .withMessage("which uniqueness rule")
              .withReport(AgentReport.QUESTION)
              .build());
      job.run();
      clock.advance(Duration.ofSeconds(30));
      job.run();

      verifyNoInteractions(notifications);
    }

    @Test
    void tapsYouOnceTheMasterLeavesQuestionUnanswered() {
      state.putTask("ABC-1", yourMoveTask().withMessage("step 2").build());
      job.run();
      state.putTask(
          "ABC-1",
          yourMoveTask()
              .withMessage("which uniqueness rule")
              .withReport(AgentReport.QUESTION)
              .build()
              .withWork(w ->
                  w.withMaster(
                      Master.defaults().withUnanswered(Turn.digestOf("which uniqueness rule")))));
      job.run();
      clock.advance(Duration.ofSeconds(10));
      job.run();

      verify(notifications, times(1)).send(argThat(sent -> "needs input".equals(sent.title())));
    }

    @Test
    void staysQuietWhenTheMasterDeploysAnApprovedTaskBeforeItSettles() {
      state.putTask(
          "ABC-1",
          yourMoveTask().withStatus(TaskStatus.CI_POLLING).withMrUrl("http://mr/1").build());
      job.run();
      state.putTask(
          "ABC-1", yourMoveTask().withStatus(TaskStatus.APPROVED).withMrUrl("http://mr/1").build());
      job.run();
      clock.advance(Duration.ofSeconds(1));
      state.putTask(
          "ABC-1", yourMoveTask().withStatus(TaskStatus.DEPLOYED).withMrUrl("http://mr/1").build());
      job.run();
      clock.advance(Duration.ofSeconds(10));
      job.run();

      verifyNoInteractions(notifications);
    }
  }

  @Nested
  class MasterModes {

    @Nested
    class WhereTheMasterJudges {

      @BeforeEach
      void masterJudging() {
        TestYourMoveJobBuilder moves = yourMoveJob().withMode("judge");
        when(configService.load()).thenReturn(moves.config());
        job = moves.build(state, notifications, worktreeChanges, configService, clock);
      }

      @Test
      void staysQuietWhileTheMasterStillReadsTheHandBack() {
        state.putTask("ABC-1", yourMoveTask().build());
        job.run();
        state.putTask("ABC-1", yourMoveTask().withStatus(TaskStatus.REVIEW_PENDING).build());

        job.run();
        clock.advance(Duration.ofSeconds(10));
        job.run();

        verifyNoInteractions(notifications);
      }
    }

    @Nested
    class WhereTheMasterActsAndKeepsNothingForYou {

      @BeforeEach
      void masterActing() {
        TestYourMoveJobBuilder moves = yourMoveJob().withMode("act");
        when(configService.load()).thenReturn(moves.config());
        job = moves.build(state, notifications, worktreeChanges, configService, clock);
      }

      @Test
      void staysQuietWhenTheMasterAttachesTheRepositoryBeforeTheRequestSettles() {
        state.putTask("ABC-1", yourMoveTask().withMessage("step 1").build());
        job.run();
        state.putTask(
            "ABC-1",
            yourMoveTask()
                .withMessage("needs the registry")
                .withReport(AgentReport.QUESTION)
                .withRepoRequest("registry")
                .build());
        job.run();
        clock.advance(Duration.ofSeconds(2));
        state.putTask("ABC-1", yourMoveTask().withMessage("repository added").build());

        job.run();
        clock.advance(Duration.ofSeconds(10));
        job.run();

        verifyNoInteractions(notifications);
      }
    }
  }
}
