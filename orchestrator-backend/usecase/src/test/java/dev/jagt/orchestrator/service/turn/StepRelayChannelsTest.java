package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

class StepRelayChannelsTest {

  @TempDir private Path root;

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final SessionTyping typing = mock(SessionTyping.class);
  private final Clock fixed = new FakeClock(Instant.ofEpochMilli(1_000));
  private final CaseDoor door = mock(CaseDoor.class);
  private StateService state;
  private StepStanding stepStanding;
  private StepRelay admittingRelay;

  @BeforeEach
  void setUp() throws IOException {
    state = stateService().withRoot(root).build();
    stepStanding = stepRelay().withRoot(root).standing(state, fixed);
    admittingRelay = stepRelay().withRoot(root).build(state, sessions, typing, door, fixed);
    Files.createDirectories(root.resolve("roles/session"));
  }

  @Test
  void typesTheStepAsOneLine() throws Exception {
    when(door.opens("ABC-42", Step.WAKE))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    Files.writeString(
        root.resolve("roles/session/brief.md"), "## wake\n\nContinue where\nyou stopped.\n");

    admittingRelay.say(
        "ABC-42", Step.WAKE, "The usage limit has reset.", stepStanding.standing("ABC-42"));

    verify(typing).say("ABC-42", "The usage limit has reset. Continue where you stopped.");
  }

  @Test
  void sendsTheTextWrittenWhereCaseSendsItAndOpensTheTurn() throws Exception {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    Files.writeString(root.resolve("roles/session/brief.md"), "## deploy\n");
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    boolean told =
        admittingRelay.write(
            "ABC-42", Step.DEPLOY, "ABC-42 is deployed", stepStanding.standing("ABC-42"));

    assertThat(told).isEqualTo(true);
    verify(sessions).writeTaskContext("ABC-42", "ABC-42 is deployed");
    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().open()).isEqualTo(true);
  }

  @Test
  void leavesTheTextWrittenUnsentAndOpensNoTurnWhereNoCaseSendsIt() throws Exception {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(false, TaskStatus.REVIEWED));
    Files.writeString(root.resolve("roles/session/brief.md"), "## deploy\n");
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    boolean told =
        admittingRelay.write(
            "ABC-42", Step.DEPLOY, "ABC-42 is deployed", stepStanding.standing("ABC-42"));

    assertThat(told).isEqualTo(false);
    verify(sessions, never()).writeTaskContext(anyString(), anyString());
    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().open()).isEqualTo(false);
  }

  @Test
  void sendsTheLineTypedWhereCaseSendsItAndOpensTheTurn() throws Exception {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    Files.writeString(root.resolve("roles/session/brief.md"), "## deploy\n");
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    boolean told =
        admittingRelay.say(
            "ABC-42", Step.DEPLOY, "ABC-42 is deployed", stepStanding.standing("ABC-42"));

    assertThat(told).isEqualTo(true);
    verify(typing).say("ABC-42", "ABC-42 is deployed");
    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().open()).isEqualTo(true);
  }

  @Test
  void leavesTheLineTypedUnsentAndOpensNoTurnWhereNoCaseSendsIt() throws Exception {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(false, TaskStatus.REVIEWED));
    Files.writeString(root.resolve("roles/session/brief.md"), "## deploy\n");
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    boolean told =
        admittingRelay.say(
            "ABC-42", Step.DEPLOY, "ABC-42 is deployed", stepStanding.standing("ABC-42"));

    assertThat(told).isEqualTo(false);
    verify(typing, never()).say(anyString(), anyString());
    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().open()).isEqualTo(false);
  }

  @Test
  void sendsBelowPendingInstructionWhereCaseSendsItAndOpensTheTurn() throws Exception {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    Files.writeString(root.resolve("roles/session/brief.md"), "## deploy\n");
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    boolean told =
        admittingRelay.relay(
            "ABC-42",
            Step.DEPLOY,
            "ABC-42 is deployed",
            StepRelay.Delivery.UNDER_FRESH,
            stepStanding.standing("ABC-42"));

    assertThat(told).isEqualTo(true);
    verify(sessions).relayUnderFresh("ABC-42", "ABC-42 is deployed");
    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().open()).isEqualTo(true);
  }

  @Test
  void leavesBelowPendingInstructionUnsentAndOpensNoTurnWhereNoCaseSendsIt() throws Exception {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(false, TaskStatus.REVIEWED));
    Files.writeString(root.resolve("roles/session/brief.md"), "## deploy\n");
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    boolean told =
        admittingRelay.relay(
            "ABC-42",
            Step.DEPLOY,
            "ABC-42 is deployed",
            StepRelay.Delivery.UNDER,
            stepStanding.standing("ABC-42"));

    assertThat(told).isEqualTo(false);
    verify(sessions, never()).relayUnder(anyString(), anyString());
    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().open()).isEqualTo(false);
  }
}
