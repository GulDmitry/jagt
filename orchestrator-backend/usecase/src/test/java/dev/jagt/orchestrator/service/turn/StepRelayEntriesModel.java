package dev.jagt.orchestrator.service.turn;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;

final class StepRelayEntriesModel {

  private StepRelayEntriesModel() {}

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
}
