package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TaskReducerSessionTiesTest {

  static Stream<Arguments> ranks() {
    return Stream.of(
        arguments(
            new SessionSign.Restarted("clear"), new SessionSign.Ended("exit"), SessionPhase.IDLE),
        arguments(new SessionSign.Ended("exit"), new SessionSign.WorkStarted(), SessionPhase.GONE),
        arguments(
            new SessionSign.WorkStarted(),
            new SessionSign.TurnFailed("overloaded"),
            SessionPhase.WORKING),
        arguments(
            new SessionSign.TurnFailed("overloaded"),
            new SessionSign.TurnEnded(null),
            SessionPhase.FAILED),
        arguments(new SessionSign.TurnEnded(null), new SessionSign.Called(), SessionPhase.IDLE),
        arguments(new SessionSign.TurnEnded(null), new SessionSign.ToolUsed(), SessionPhase.IDLE),
        arguments(
            new SessionSign.Restarted("clear"), new SessionSign.WorkStarted(), SessionPhase.IDLE),
        arguments(
            new SessionSign.Ended("exit"), new SessionSign.TurnEnded(null), SessionPhase.GONE));
  }

  @ParameterizedTest
  @MethodSource("ranks")
  @Tag("scenario:session-host/a-tie-goes-to-the-higher-ranking-sign")
  void higherRankDecidesWhicheverArrivesFirst(
      SessionSign higher, SessionSign lower, SessionPhase expected) {
    var higherFirst = SessionSignsModel.ties(List.of(List.of(higher, lower)));
    var lowerFirst = SessionSignsModel.ties(List.of(List.of(lower, higher)));

    assertThat(Liveness.phase(SessionSignsModel.landed(higherFirst))).isEqualTo(expected);
    assertThat(Liveness.phase(SessionSignsModel.landed(lowerFirst))).isEqualTo(expected);
  }
}
