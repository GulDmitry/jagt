package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TaskReducerSessionTiesTest {

  @Test
  @Tag("scenario:session-host/an-end-and-a-restart-of-one-instant")
  void theLaterArrivalDecidesWhenEndAndRestartAreStampedAtOneInstant() {
    var restartedLast =
        SessionSignsModel.ties(
            List.of(List.of(new SessionSign.Ended("exit"), new SessionSign.Restarted(null))));
    var endedLast =
        SessionSignsModel.ties(
            List.of(List.of(new SessionSign.Restarted(null), new SessionSign.Ended("exit"))));

    assertThat(Liveness.phase(SessionSignsModel.landed(restartedLast)))
        .isEqualTo(SessionPhase.IDLE);
    assertThat(Liveness.phase(SessionSignsModel.landed(endedLast))).isEqualTo(SessionPhase.GONE);
  }
}
