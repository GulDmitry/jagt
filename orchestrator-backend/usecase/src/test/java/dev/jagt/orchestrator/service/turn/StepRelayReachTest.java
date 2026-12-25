package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.onLostHost;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BiFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class StepRelayReachTest {

  @TempDir private Path root;

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final SessionTyping typing = mock(SessionTyping.class);
  private final FakeClock fixed = new FakeClock();
  private final CaseDoor door = mock(CaseDoor.class);
  private StateService state;
  private StepStanding stepStanding;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
    stepStanding = stepRelay().withRoot(root).standing(state, fixed);
  }

  @Test
  void relaysTheHeldStepOnlyOnceReadThroughTheSeamSucceeds() {
    ReachLedger ledger = new ReachLedger();
    ledger.lost(new ReachLost("gh", "git.example.test", List.of(), "token rejected"));
    state.putTask("ABC-42", onLostHost(TaskStatus.DEPLOYED));
    StepRelay held = stepRelay().withRoot(root).build(state, sessions, typing, door, fixed, ledger);
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.DEPLOYED));

    boolean whileLost =
        held.relay(
            "ABC-42",
            Step.DEPLOY,
            "ABC-42 is deployed",
            StepRelay.Delivery.CONTEXT,
            stepStanding.standing("ABC-42"));
    ledger.reached("gh", "git.example.test");
    boolean afterRead =
        held.relay(
            "ABC-42",
            Step.DEPLOY,
            "ABC-42 is deployed",
            StepRelay.Delivery.CONTEXT,
            stepStanding.standing("ABC-42"));

    assertThat(whileLost).isFalse();
    assertThat(afterRead).isTrue();
    verify(sessions, times(1)).writeTaskContext("ABC-42", "ABC-42 is deployed");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.service.turn.StepRelayEntriesModel#entries")
  void relaysNothingOnAnyEntryWhileTheNeededSeamIsLost(
      String kind, BiFunction<StepRelay, SessionStanding, Boolean> entry) {
    ReachLedger ledger = new ReachLedger();
    ledger.lost(new ReachLost("gh", "git.example.test", List.of(), "token rejected"));
    state.putTask("ABC-42", onLostHost(TaskStatus.REVIEWED));
    StepRelay held = stepRelay().withRoot(root).build(state, sessions, typing, door, fixed, ledger);
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    when(door.roundDue("ABC-42", "deploy")).thenReturn(true);

    boolean relayed = entry.apply(held, SessionStanding.of(state.task("ABC-42").orElseThrow()));

    assertThat(relayed).isFalse();
    verifyNoInteractions(sessions, typing);
  }
}
