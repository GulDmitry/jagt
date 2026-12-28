package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.StopEndings;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BrakeStopsTest {

  private final FakeClock clock = new FakeClock();

  @TempDir private Path root;

  @Test
  void anOpenTaskStopsUnownedWhenTheBrakeHalts() {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build());

    new BrakeStops(state, new OwedStops(state, clock), new StopEndings(state, clock))
        .halted("3 tasks in a row the Master moved ended badly");

    TaskStop owed = state.task("ABC-42").orElseThrow().standing().pendingStop();
    assertThat(owed).isNotNull();
    assertThat(owed.trigger()).isEqualTo(TaskStop.Trigger.UNOWNED);
    assertThat(owed.evidence()).contains("3 tasks in a row the Master moved ended badly");
  }

  @Test
  void aFinishedOrStoppedTaskOwesNoStopWhenTheBrakeHalts() {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-41", TaskStateBuilder.of("api", "/wt1", TaskStatus.DONE).build());
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("api", "/wt2", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withStop(new TaskStop(TaskStop.Trigger.ROUNDS, 1L, "same round"))));

    new BrakeStops(state, new OwedStops(state, clock), new StopEndings(state, clock))
        .halted("3 tasks in a row the Master moved ended badly");

    assertThat(state.task("ABC-41").orElseThrow().standing().pendingStop()).isNull();
    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop()).isNull();
  }

  @Test
  void theRestoreEndsTheHaltsStopAndKeepsAnotherUnownedStop() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-41",
        TaskStateBuilder.of("api", "/wt1", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w ->
                w.withStop(
                    new TaskStop(
                        TaskStop.Trigger.UNOWNED,
                        1L,
                        "the act brake halted the Master: 3 tasks; `act` restores it"))));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("api", "/wt2", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w ->
                w.withStop(
                    new TaskStop(
                        TaskStop.Trigger.UNOWNED,
                        1L,
                        "roles.master.mine keeps no answer: undecided"))));

    new BrakeStops(state, new OwedStops(state, clock), new StopEndings(state, clock)).restored();

    assertThat(state.task("ABC-41").orElseThrow().work().stopped()).isFalse();
    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isTrue();
  }
}
