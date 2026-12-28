package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StepRelayTest {

  private static final String DEPLOY_CASE =
      """
      ## deploy

      step: deploy
      at: DEPLOYED
      by: jagt
      replies: any; plain
      The task is live.
      """;

  @TempDir private Path root;

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final SessionTyping typing = mock(SessionTyping.class);
  private final Clock fixed = new FakeClock(Instant.ofEpochMilli(1_000));
  private final CaseDoor door = mock(CaseDoor.class);
  private StateService state;
  private StepStanding stepStanding;
  private StepRelay relay;
  private StepRelay admittingRelay;

  @BeforeEach
  void setUp() throws IOException {
    state = stateService().withRoot(root).build();
    stepStanding = stepRelay().withRoot(root).standing(state, fixed);
    relay = stepRelay().withRoot(root).build(state, sessions, typing, fixed);
    admittingRelay = stepRelay().withRoot(root).build(state, sessions, typing, door, fixed);
    Files.createDirectories(root.resolve("roles/session"));
  }

  @Test
  void tellsTheSessionTheStepsFactsThenWhatTheBriefAsks() throws Exception {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    Files.writeString(
        root.resolve("roles/session/brief.md"), "## deploy\n\nopen it in a browser\n");

    admittingRelay.relay(
        "ABC-42",
        Step.DEPLOY,
        "ABC-42 is deployed:\n- proj: 01234567 on dev",
        StepRelay.Delivery.CONTEXT,
        stepStanding.standing("ABC-42"));

    verify(sessions)
        .writeTaskContext(
            "ABC-42", "ABC-42 is deployed:\n- proj: 01234567 on dev\n\nopen it in a browser");
  }

  @Test
  void tellsTheFactsAloneAtStepTheBriefLeavesEmpty() throws Exception {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    Files.writeString(root.resolve("roles/session/brief.md"), "## deploy\n");

    admittingRelay.relay(
        "ABC-42",
        Step.DEPLOY,
        "ABC-42 is deployed:\n- proj: 01234567 on dev",
        StepRelay.Delivery.CONTEXT,
        stepStanding.standing("ABC-42"));

    verify(sessions).writeTaskContext("ABC-42", "ABC-42 is deployed:\n- proj: 01234567 on dev");
  }

  @Test
  void relaysStepOnceWhileTheSessionHoldsTheTurnItOpened() {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    admittingRelay.relay(
        "ABC-42",
        Step.DEPLOY,
        "ABC-42 is deployed",
        StepRelay.Delivery.CONTEXT,
        stepStanding.standing("ABC-42"));

    boolean again =
        admittingRelay.relay(
            "ABC-42",
            Step.DEPLOY,
            "ABC-42 is deployed",
            StepRelay.Delivery.CONTEXT,
            stepStanding.standing("ABC-42"));

    assertThat(again).isFalse();
    verify(sessions, times(1)).writeTaskContext("ABC-42", "ABC-42 is deployed");
  }

  @Test
  void relaysStepCaseSendsAtTheTasksStatus() throws Exception {
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    relay.relay(
        "ABC-42",
        Step.DEPLOY,
        "ABC-42 is deployed",
        StepRelay.Delivery.CONTEXT,
        stepStanding.standing("ABC-42"));

    verify(sessions).writeTaskContext("ABC-42", "ABC-42 is deployed");
  }

  @Test
  void tellsTheSessionNothingWhenTheTaskMovedOnBetweenTheCheckAndTheClaim() {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    StepRelay.Claim claim =
        new StepRelay.Claim(
            SessionStanding.of(TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build()),
            _ -> StandingClaims.Claimed.MOVED_ON,
            _ -> false);

    assertThatThrownBy(() ->
            admittingRelay.relay(
                "ABC-42", Step.DEPLOY, "ABC-42 is deployed", StepRelay.Delivery.CONTEXT, claim))
        .isInstanceOf(TaskMovedOn.class);

    verify(sessions, never()).writeTaskContext(anyString(), anyString());
  }
}
