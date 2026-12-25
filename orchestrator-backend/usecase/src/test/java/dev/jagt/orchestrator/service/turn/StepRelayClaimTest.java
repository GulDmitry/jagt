package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.event.KeyValuePair;

class StepRelayClaimTest {

  @TempDir private Path root;

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final SessionTyping typing = mock(SessionTyping.class);
  private final FakeClock fixed = new FakeClock();
  private final CaseDoor door = mock(CaseDoor.class);
  private StateService state;
  private StepStanding stepStanding;
  private StepRelay admittingRelay;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
    stepStanding = stepRelay().withRoot(root).standing(state, fixed);
    admittingRelay = stepRelay().withRoot(root).build(state, sessions, typing, door, fixed);
  }

  @Test
  void sendsStepOnceWhenJagtDiesWhileTellingTheSession() {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    when(sessions.writeTaskContext("ABC-42", "ABC-42 is deployed"))
        .thenThrow(new Error("jagt died"));
    assertThatThrownBy(() ->
            admittingRelay.relay(
                "ABC-42",
                Step.DEPLOY,
                "ABC-42 is deployed",
                StepRelay.Delivery.CONTEXT,
                stepStanding.standing("ABC-42")))
        .isInstanceOf(Error.class);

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
  void sendsStepAgainWhenTellingTheSessionFailed() {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    when(sessions.writeTaskContext("ABC-42", "ABC-42 is deployed"))
        .thenThrow(new Processes.CommandFailed("window closed"))
        .thenReturn("written");
    assertThatThrownBy(() ->
            admittingRelay.relay(
                "ABC-42",
                Step.DEPLOY,
                "ABC-42 is deployed",
                StepRelay.Delivery.CONTEXT,
                stepStanding.standing("ABC-42")))
        .isInstanceOf(IllegalStateException.class);

    boolean again =
        admittingRelay.relay(
            "ABC-42",
            Step.DEPLOY,
            "ABC-42 is deployed",
            StepRelay.Delivery.CONTEXT,
            stepStanding.standing("ABC-42"));

    assertThat(again).isTrue();
  }

  @Test
  void logsAtInfoWhenJagtsOwnStopCutTheClaimedStep() {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    when(sessions.writeTaskContext("ABC-42", "ABC-42 is deployed"))
        .thenThrow(new Processes.Stopped(List.of("tmux", "set-option")));
    StepRelay.Claim claim =
        new StepRelay.Claim(
            stepStanding.standing("ABC-42"), _ -> StandingClaims.Claimed.LANDED, _ -> true);

    try (FakeLogCapture log = new FakeLogCapture(StepStanding.class)) {
      assertThatThrownBy(() ->
              admittingRelay.relay(
                  "ABC-42", Step.DEPLOY, "ABC-42 is deployed", StepRelay.Delivery.CONTEXT, claim))
          .isInstanceOf(Processes.Stopped.class);

      assertThat(log.events())
          .extracting(ILoggingEvent::getLevel, ILoggingEvent::getMessage)
          .containsExactly(tuple(Level.INFO, "claimed step stopped with jagt"));
      assertThat(log.events().get(0).getKeyValuePairs())
          .anyMatch(pair -> "effect".equals(pair.key) && "the claim undone".equals(pair.value));
    }
  }

  @Test
  void announcesTheTurnTheClaimOpened() {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    StepRelay.Claim claim =
        new StepRelay.Claim(
            stepStanding.standing("ABC-42"), _ -> StandingClaims.Claimed.LANDED, _ -> true);

    try (FakeLogCapture log = new FakeLogCapture(TaskTurns.class)) {
      admittingRelay.relay(
          "ABC-42", Step.DEPLOY, "ABC-42 is deployed", StepRelay.Delivery.CONTEXT, claim);

      assertThat(log.events())
          .filteredOn(event -> "turn opened".equals(event.getMessage()))
          .singleElement()
          .extracting(ILoggingEvent::getKeyValuePairs)
          .asInstanceOf(InstanceOfAssertFactories.LIST)
          .contains(
              new KeyValuePair("step", "deploy"), new KeyValuePair("status", TaskStatus.REVIEWED));
    }
  }

  @Test
  void logsAtErrorWhenTheClaimedStepFailedForAnyOtherCause() {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    when(sessions.writeTaskContext("ABC-42", "ABC-42 is deployed"))
        .thenThrow(new Processes.CommandFailed("window gone"));
    StepRelay.Claim claim =
        new StepRelay.Claim(
            stepStanding.standing("ABC-42"), _ -> StandingClaims.Claimed.LANDED, _ -> true);

    try (FakeLogCapture log = new FakeLogCapture(StepStanding.class)) {
      assertThatThrownBy(() ->
              admittingRelay.relay(
                  "ABC-42", Step.DEPLOY, "ABC-42 is deployed", StepRelay.Delivery.CONTEXT, claim))
          .isInstanceOf(IllegalStateException.class);

      assertThat(log.events())
          .extracting(ILoggingEvent::getLevel, ILoggingEvent::getMessage)
          .containsExactly(tuple(Level.ERROR, "claimed step failed"));
    }
  }
}
