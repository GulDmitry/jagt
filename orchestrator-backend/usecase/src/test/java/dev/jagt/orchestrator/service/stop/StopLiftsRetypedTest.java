package dev.jagt.orchestrator.service.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.StopDue;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.ModelTier;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StopLiftsRetypedTest {

  private final FakeClock clock = new FakeClock();

  private final StopDue unowned =
      new StopDue(TaskStop.Trigger.UNOWNED, "roles.master.mine keeps no lift: left");

  @TempDir private Path root;

  @Test
  void theLeftLoopStandsUnownedInItsPlace() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withStop(new TaskStop(TaskStop.Trigger.ROUNDS, 4_000, "same round"))));

    taskStops().withRoot(root).lifts(state, clock).retyped("ABC-42", "ROUNDS@4000", unowned);

    TaskStop standing = state.task("ABC-42").orElseThrow().work().stop();
    assertThat(standing)
        .isEqualTo(
            new TaskStop(
                TaskStop.Trigger.UNOWNED,
                Instant.parse("2026-10-23T10:00:00Z").toEpochMilli(),
                unowned.evidence(),
                null,
                null,
                TaskStop.Trigger.ROUNDS));
  }

  @Test
  void theRetypedStopIsReturnedAsItStands() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withStop(new TaskStop(TaskStop.Trigger.ROUNDS, 4_000, "same round"))));

    var retyped =
        taskStops().withRoot(root).lifts(state, clock).retyped("ABC-42", "ROUNDS@4000", unowned);

    assertThat(retyped)
        .isEqualTo(Optional.ofNullable(state.task("ABC-42").orElseThrow().work().stop()));
  }

  @Test
  void aRepeatedFailureLeftUnownedStillLiftsOnTheNextTier() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.stop(new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 4_000, "unit-tests")))
            .build()
            .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 0))));
    StopLifts lifts = taskStops().withRoot(root).lifts(state, clock);
    lifts.retyped("ABC-42", "UNCHANGED_FAILURE@4000", unowned);

    boolean nextTier = lifts.liftPressed("ABC-42");

    TaskState lifted = state.task("ABC-42").orElseThrow();
    assertThat(nextTier).isTrue();
    assertThat(lifted.work().stopped()).isFalse();
    assertThat(Objects.requireNonNull(lifted.work().tier()).current()).isEqualTo("opus");
  }

  @Test
  void aStopSetSinceIsLeftAsItStands() {
    StateService state = stateService().withRoot(root).build();
    TaskStop later = new TaskStop(TaskStop.Trigger.STALLED, 6_000, "3 idle rounds");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withStop(later)));

    var retyped =
        taskStops().withRoot(root).lifts(state, clock).retyped("ABC-42", "ROUNDS@4000", unowned);

    assertThat(retyped).isEmpty();
    assertThat(state.task("ABC-42").orElseThrow().work().stop()).isEqualTo(later);
  }
}
