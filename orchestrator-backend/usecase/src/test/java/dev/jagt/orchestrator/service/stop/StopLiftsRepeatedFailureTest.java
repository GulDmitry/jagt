package dev.jagt.orchestrator.service.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.VerificationBeat;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StopLiftsRepeatedFailureTest {

  private final Clock clock = new FakeClock(Instant.ofEpochMilli(100_000_000));

  @TempDir private Path root;

  private StateService state;
  private StopLifts lifts;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    lifts = taskStops().withRoot(root).lifts(state, clock);
  }

  @Test
  void liftOfRepeatedFailureVerifiesTheSameTreeAgain() {
    state.putTask(
        "ABC-42",
        state
            .reducer()
            .gates()
            .told(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
                    .work(wb ->
                        wb.stop(
                            new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 5, "compile again")))
                    .build(),
                ToldOnce.Kind.VERIFY_FAILED,
                "tree-4f2a9c1"));

    lifts.liftPressed("ABC-42");

    assertThat(
            state
                .task("ABC-42")
                .orElseThrow()
                .round()
                .toldOrNone()
                .said(ToldOnce.Kind.VERIFY_FAILED, "tree-4f2a9c1"))
        .isFalse();
  }

  @Test
  void liftOfRepeatedFailureAtVerifyingIsNotStoppedAgainByTheNextReconcileTick() {
    state.putTask(
        "ABC-42",
        VerificationBeat.repeated(
            VerificationBeat.started(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
                    .work(wb ->
                        wb.stop(
                            new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 5, "compile again")))
                    .build(),
                clock.millis())));
    lifts.liftPressed("ABC-42");

    Decision decided =
        new Reconciliations(state, clock)
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(10)), Arbiter.Profile.OFF, () -> false)
            .decision();

    assertThat(decided).isEqualTo(new Decision.Stay());
  }
}
