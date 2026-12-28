package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import org.junit.jupiter.api.Test;

class StandingMovesRetypedTest {

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private final TaskStop unowned =
      new TaskStop(TaskStop.Trigger.UNOWNED, 9_000, "roles.master.mine keeps no lift: left");

  @Test
  void aLoopTheMasterLeftStandsUnownedInItsPlaceKeepingItsLift() {
    TaskStop rounds = new TaskStop(TaskStop.Trigger.ROUNDS, 4_000, "same round");
    TaskState stopped =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withStop(rounds));

    TaskState retyped = reducer.standing().retyped(stopped, rounds.key(), unowned, 9_000);

    assertThat(retyped.work().stop())
        .isEqualTo(
            new TaskStop(
                TaskStop.Trigger.UNOWNED,
                9_000,
                "roles.master.mine keeps no lift: left",
                null,
                null,
                TaskStop.Trigger.ROUNDS));
  }

  @Test
  void aStopThatEndsOnHostReadIsNotRetyped() {
    TaskStop checks = new TaskStop(TaskStop.Trigger.CHECKS, 4_000, "checks unread");
    TaskState stopped =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withWork(w -> w.withStop(checks));

    TaskState retyped = reducer.standing().retyped(stopped, checks.key(), unowned, 9_000);

    assertThat(retyped.work().stop()).isEqualTo(checks);
  }

  @Test
  void aStopSetSinceTheLeavingIsNotRetyped() {
    TaskStop rounds = new TaskStop(TaskStop.Trigger.ROUNDS, 4_000, "same round");
    TaskStop later = new TaskStop(TaskStop.Trigger.STALLED, 6_000, "stalled");
    TaskState stopped =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withStop(later));

    TaskState retyped = reducer.standing().retyped(stopped, rounds.key(), unowned, 9_000);

    assertThat(retyped.work().stop()).isEqualTo(later);
  }
}
