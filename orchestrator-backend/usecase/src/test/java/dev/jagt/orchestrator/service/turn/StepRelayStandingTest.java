package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class StepRelayStandingTest {

  @TempDir private Path root;

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final SessionTyping typing = mock(SessionTyping.class);
  private final FakeClock fixed = new FakeClock();
  private final CaseDoor door = mock(CaseDoor.class);
  private StateService state;
  private TaskTurns turns;
  private StepRelay admittingRelay;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
    turns = taskTurns().build(state, fixed);
    admittingRelay = stepRelay().withRoot(root).build(state, sessions, typing, door, fixed);
  }

  static Stream<Arguments> entries() {
    return Stream.of(
        Arguments.of(
            "relay",
            (BiFunction<StepRelay, SessionStanding, Boolean>)
                (relay, read) ->
                    relay.relay(
                        "ABC-42",
                        Step.DEPLOY,
                        "ABC-42 is deployed",
                        StepRelay.Delivery.CONTEXT,
                        read)),
        Arguments.of(
            "relayRound",
            (BiFunction<StepRelay, SessionStanding, Boolean>)
                (relay, read) ->
                    relay.relay(
                        "ABC-42",
                        Step.DEPLOY,
                        "ABC-42 is deployed",
                        StepRelay.Delivery.ROUND,
                        read)),
        Arguments.of(
            "relayUnder",
            (BiFunction<StepRelay, SessionStanding, Boolean>)
                (relay, read) ->
                    relay.relay(
                        "ABC-42",
                        Step.DEPLOY,
                        "ABC-42 is deployed",
                        StepRelay.Delivery.UNDER,
                        read)),
        Arguments.of(
            "relay with a claim",
            (BiFunction<StepRelay, SessionStanding, Boolean>)
                (relay, read) ->
                    relay.relay(
                        "ABC-42",
                        Step.DEPLOY,
                        "ABC-42 is deployed",
                        StepRelay.Delivery.CONTEXT,
                        new StepRelay.Claim(read, _ -> StandingClaims.Claimed.LANDED, _ -> true))),
        Arguments.of(
            "relayRound with a claim",
            (BiFunction<StepRelay, SessionStanding, Boolean>)
                (relay, read) ->
                    relay.relay(
                        "ABC-42",
                        Step.DEPLOY,
                        "ABC-42 is deployed",
                        StepRelay.Delivery.ROUND,
                        new StepRelay.Claim(read, _ -> StandingClaims.Claimed.LANDED, _ -> true))),
        Arguments.of(
            "relayUnder with a claim",
            (BiFunction<StepRelay, SessionStanding, Boolean>)
                (relay, read) ->
                    relay.relay(
                        "ABC-42",
                        Step.DEPLOY,
                        "ABC-42 is deployed",
                        StepRelay.Delivery.UNDER,
                        new StepRelay.Claim(read, _ -> StandingClaims.Claimed.LANDED, _ -> true))),
        Arguments.of(
            "write",
            (BiFunction<StepRelay, SessionStanding, Boolean>)
                (relay, read) -> relay.write("ABC-42", Step.DEPLOY, "ABC-42 is deployed", read)),
        Arguments.of(
            "say",
            (BiFunction<StepRelay, SessionStanding, Boolean>)
                (relay, read) -> relay.say("ABC-42", Step.DEPLOY, "ABC-42 is deployed", read)),
        Arguments.of(
            "relayComposed",
            (BiFunction<StepRelay, SessionStanding, Boolean>)
                (relay, read) ->
                    relay.relayComposed(
                        "ABC-42",
                        List.of(Step.DEPLOY),
                        "ABC-42 is deployed",
                        TaskStatus.REVIEWED,
                        read)));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("entries")
  void relaysNothingWhenTheTurnMovedOnSinceTheTaskWasRead(
      String kind, BiFunction<StepRelay, SessionStanding, Boolean> entry) {
    when(door.opens("ABC-42", Step.DEPLOY))
        .thenReturn(new CaseDoor.Admission(true, TaskStatus.REVIEWED));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    final SessionStanding read = SessionStanding.of(state.task("ABC-42").orElseThrow());
    turns.opened("ABC-42", "answered", "the human answered", TaskStatus.DEPLOYED);
    when(door.roundDue("ABC-42", "deploy")).thenReturn(true);
    Turn before = turns.of("ABC-42");

    assertThatThrownBy(() -> entry.apply(admittingRelay, read)).isInstanceOf(TaskMovedOn.class);

    verifyNoInteractions(sessions, typing);
    assertThat(turns.of("ABC-42")).isEqualTo(before);
  }
}
