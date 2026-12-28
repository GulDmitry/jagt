package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class StandingMovesDecidedTest {

  private static final StandingMoves STOPS =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {})
          .standing();

  @Test
  void aTaskTheStepsLeaveStayingIsReadForWhereItStands() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(1_000L))
            .build();

    StandingMoves.Reading reading =
        STOPS.decided(
            task, Arbiter.Profile.OFF, Budgets.uniform(Duration.ofMinutes(10)), 3_600_000L);

    assertThat(reading.decision()).isEqualTo(new Decision.Stay());
    assertThat(reading.stuck()).contains(new Stuck(Stuck.Reason.NO_SESSION, "SESSION_TURN"));
  }
}
