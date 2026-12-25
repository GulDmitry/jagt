package dev.jagt.orchestrator.capability.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.ModelTier;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LiftCapabilityTest {

  @Test
  void clearsTheStopAndTellsTheHumanWhatMovesAgain(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.STALLED, 2, "3 rounds")))
            .build());
    SessionRelay sessions = mock(SessionRelay.class);
    LiftCapability lift =
        new LiftCapability(taskStops().withRoot(root).lifts(state, new FakeClock()), sessions);

    var outcome = lift.run("ABC-1");

    assertThat(lift.action()).isEqualTo(TaskAction.LIFT);
    assertThat(state.task("ABC-1").orElseThrow().work().stopped()).isFalse();
    assertThat(outcome.message())
        .isEqualTo(
            "lift ABC-1: auto-review and the arbiter may move it again; its rounds count anew");
    verify(sessions, never()).restartOnTier("ABC-1");
  }

  @Test
  void startsTheSessionOnTheNextTierWhereTheStopIsRepeatedFailure(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.stop(new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 2, "unit-tests again")))
            .build()
            .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 0))));
    SessionRelay sessions = mock(SessionRelay.class);
    when(sessions.restartOnTier("ABC-1")).thenReturn("session started on opus");
    LiftCapability lift =
        new LiftCapability(taskStops().withRoot(root).lifts(state, new FakeClock()), sessions);

    var outcome = lift.run("ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().work().stopped()).isFalse();
    assertThat(outcome.message()).isEqualTo("lift ABC-1 on the next tier: session started on opus");
  }
}
