package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StepRelayDoorTest {

  private static final String DEPLOY_CASE =
      """
      ## deploy

      step: deploy
      at: DEPLOYED
      by: jagt
      replies: any; plain
      The task is live.
      """;

  private static final String VERIFY_CASE =
      """
      ## verify

      step: verify
      at: VERIFYING
      by: jagt
      replies: any; plain
      The command failed.
      """;

  @TempDir private Path root;

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final SessionTyping typing = mock(SessionTyping.class);
  private final Clock fixed = new FakeClock(Instant.ofEpochMilli(1_000));
  private StateService state;
  private StepStanding stepStanding;
  private StepRelay relay;

  @BeforeEach
  void setUp() throws IOException {
    state = stateService().withRoot(root).build();
    stepStanding = stepRelay().withRoot(root).standing(state, fixed);
    relay = stepRelay().withRoot(root).build(state, sessions, typing, fixed);
    Files.createDirectories(root.resolve("roles/session"));
  }

  @Test
  void sendsNothingAndRecordsMissWhereNoCaseSendsTheStepAtTheTasksStatus() throws Exception {
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    boolean told =
        relay.relay(
            "ABC-42",
            Step.DEPLOY,
            "ABC-42 is deployed",
            StepRelay.Delivery.CONTEXT,
            stepStanding.standing("ABC-42"));

    assertThat(told).isFalse();
    verify(sessions, never()).writeTaskContext(anyString(), anyString());
    assertThat(Files.readString(root.resolve("records/misses.jsonl")))
        .isEqualTo(
            "{\"at\":1000,\"task\":\"ABC-42\",\"step\":\"deploy\",\"status\":\"IN_PROGRESS\",\""
                + "by\":\"jagt\"}\n");
  }

  @Test
  void sendsNothingAndRecordsMissWhereTheStepWasSetOffBySomeoneItsCaseDoesNotName()
      throws Exception {
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    boolean told =
        OriginContext.as(
            ActionOrigin.BOARD,
            () ->
                relay.relay(
                    "ABC-42",
                    Step.DEPLOY,
                    "ABC-42 is deployed",
                    StepRelay.Delivery.CONTEXT,
                    stepStanding.standing("ABC-42")));

    assertThat(told).isFalse();
    verify(sessions, never()).writeTaskContext(anyString(), anyString());
    assertThat(Files.readString(root.resolve("records/misses.jsonl")))
        .isEqualTo(
            "{\"at\":1000,\"task\":\"ABC-42\",\"step\":\"deploy\",\"status\":\"DEPLOYED\",\"by"
                + "\":\"human\"}\n");
  }

  @Test
  void relaysStepSessionsOwnCallSetsOffAsJagtsAnswerToIt() throws Exception {
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    boolean told =
        OriginContext.as(
            ActionOrigin.MCP,
            () ->
                relay.relay(
                    "ABC-42",
                    Step.DEPLOY,
                    "ABC-42 is deployed",
                    StepRelay.Delivery.CONTEXT,
                    stepStanding.standing("ABC-42")));

    assertThat(told).isTrue();
  }

  @Test
  void owesTheMissToTheRowWhereNoCaseSendsTheStepAtItsStatus() throws Exception {
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    relay.relay(
        "ABC-42",
        Step.DEPLOY,
        "ABC-42 is deployed",
        StepRelay.Delivery.CONTEXT,
        stepStanding.standing("ABC-42"));

    assertThat(state.task("ABC-42").orElseThrow().work().stop()).isNull();
    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(
            TaskStop.Trigger.MISS, "no case sends deploy at IN_PROGRESS, set off by jagt");
  }

  @Test
  void stopsTheTaskInsteadOfSendingFourthReviewRoundRunning() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());
    List<Step> steps = List.of(Step.ROUND_THREADS, Step.THREADS_DONE);
    relay.relayComposed(
        "ABC-42",
        steps,
        "mia: Why is this loop not bounded?",
        TaskStatus.REVIEWED,
        stepStanding.standing("ABC-42"));
    relay.relayComposed(
        "ABC-42",
        steps,
        "mia: Why is this map not sorted?",
        TaskStatus.REVIEWED,
        stepStanding.standing("ABC-42"));
    relay.relayComposed(
        "ABC-42",
        steps,
        "mia: Why is this name so long?",
        TaskStatus.REVIEWED,
        stepStanding.standing("ABC-42"));

    boolean told =
        relay.relayComposed(
            "ABC-42",
            steps,
            "mia: Why is this test so short?",
            TaskStatus.REVIEWED,
            stepStanding.standing("ABC-42"));

    assertThat(told).isFalse();
    verify(sessions, times(3)).relayFresh(anyString(), anyString());
    assertThat(state.task("ABC-42").orElseThrow().work().stop())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(
            TaskStop.Trigger.ROUNDS,
            "round-threads+round-threads-done sent 3 rounds running in 24h; the next one was not");
  }

  @Test
  void relaysTheMastersAnswerWhereItsSessionCaseSendsIt() throws Exception {
    Files.writeString(
        root.resolve("roles/session/cases.md"),
        """
        ## answered

        step: answered
        at: IN_PROGRESS
        by: master
        replies: any; plain
        The Master answers.
        """);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    boolean told =
        OriginContext.as(
            ActionOrigin.MASTER,
            () ->
                relay.relay(
                    "ABC-42",
                    Step.ANSWERED,
                    "Keep the old keys.",
                    StepRelay.Delivery.CONTEXT,
                    stepStanding.standing("ABC-42")));

    assertThat(told).isTrue();
  }

  @Nested
  class AfterTwoRedVerificationRounds {

    @BeforeEach
    void twoRoundsWereSent() throws Exception {
      Files.writeString(root.resolve("roles/session/cases.md"), VERIFY_CASE);
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
      relay.relay(
          "ABC-42",
          Step.VERIFY,
          "BUILD FAILED in CartTest",
          StepRelay.Delivery.ROUND,
          stepStanding.standing("ABC-42"));
      relay.relay(
          "ABC-42",
          Step.VERIFY,
          "BUILD FAILED in OrderTest",
          StepRelay.Delivery.ROUND,
          stepStanding.standing("ABC-42"));
    }

    @Test
    void stopsTheTaskInsteadOfSendingFourthRedVerificationRunning() {
      relay.relay(
          "ABC-42",
          Step.VERIFY,
          "BUILD FAILED in CartTest again",
          StepRelay.Delivery.ROUND,
          stepStanding.standing("ABC-42"));

      boolean told =
          relay.relay(
              "ABC-42",
              Step.VERIFY,
              "BUILD FAILED in PaymentTest",
              StepRelay.Delivery.ROUND,
              stepStanding.standing("ABC-42"));

      assertThat(told).isFalse();
      verify(sessions, times(3)).writeTaskContext(anyString(), anyString());
      assertThat(state.task("ABC-42").orElseThrow().work().stop())
          .extracting(TaskStop::trigger, TaskStop::evidence)
          .containsExactly(
              TaskStop.Trigger.ROUNDS, "verify sent 3 rounds running in 24h; the next one was not");
    }

    @Test
    void sendsThirdRedVerificationRunning() {
      boolean told =
          relay.relay(
              "ABC-42",
              Step.VERIFY,
              "BUILD FAILED in PaymentTest",
              StepRelay.Delivery.ROUND,
              stepStanding.standing("ABC-42"));

      assertThat(told).isTrue();
      assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
    }
  }
}
