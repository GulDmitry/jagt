package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.StepPolicy.StopRow;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JudgeRoundEffectOwedStopsTest {

  @TempDir private Path root;

  @Test
  void anOwedStopFactWhileStoppedIsDiscardedAndTheLiftLeavesTheTaskRunning() {
    StateService state = stateService().withRoot(root).build();
    FakeClock clock = new FakeClock();
    FlowReports flow = flowReports().build(state, clock);
    StandingClaims claims = new StandingClaims(state, clock, flow);
    TaskStop standing = new TaskStop(TaskStop.Trigger.CHECKS, 5, "checks unread");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(standing))
            .build());
    var stops = taskStops().withRoot(root).build(state, clock);
    new OwedStops(state, clock).owe("ABC-42", StopRow.MISS.due("no case sends it"));
    ReconcileEffects effects =
        reconcileEffects(state).build(List.of(new JudgeRoundEffect(claims, state)), stops);
    Reconciliations reconciler = flowReports().reconciliations(state, clock);
    Budgets budgets = Budgets.uniform(Duration.ofMinutes(5));
    ArbiterConfig arbiter = ConfigFile.defaults().arbiter();

    Decision owed =
        reconciler.reconcile("ABC-42", budgets, arbiter.profile(), () -> false).decision();
    effects.apply("ABC-42", owed, state.task("ABC-42").orElseThrow().standing().statusSince());

    TaskState reconciled = state.task("ABC-42").orElseThrow();
    assertThat(reconciled.standing().pendingStop()).isNull();
    assertThat(reconciled.work().stop()).isEqualTo(standing);

    taskStops().withRoot(root).lifts(state, clock).lift("ABC-42");
    Decision lifted =
        reconciler.reconcile("ABC-42", budgets, arbiter.profile(), () -> false).decision();
    effects.apply("ABC-42", lifted, state.task("ABC-42").orElseThrow().standing().statusSince());

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
  }

  @Test
  void theOldestOwedStopIsWrittenAndTheNextStaysOwed() {
    StateService state = stateService().withRoot(root).build();
    FakeClock clock = new FakeClock();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    OwedStops owed = new OwedStops(state, clock);
    owed.owe("ABC-42", StopRow.MISS.due("no case sends it"));
    owed.owe("ABC-42", StopRow.ACCEPTANCE_FAILED.due("row 3 unmet"));
    var stops = taskStops().withRoot(root).build(state, clock);
    StandingClaims claims = new StandingClaims(state, clock, flowReports().build(state, clock));
    ReconcileEffects effects =
        reconcileEffects(state).build(List.of(new JudgeRoundEffect(claims, state)), stops);
    Decision due =
        flowReports()
            .reconciliations(state, clock)
            .reconcile(
                "ABC-42",
                Budgets.uniform(Duration.ofMinutes(5)),
                ConfigFile.defaults().arbiter().profile(),
                () -> false)
            .decision();

    effects.apply("ABC-42", due, state.task("ABC-42").orElseThrow().standing().statusSince());

    TaskState reconciled = state.task("ABC-42").orElseThrow();
    assertThat(Objects.requireNonNull(reconciled.work().stop()).trigger())
        .isEqualTo(TaskStop.Trigger.MISS);
    assertThat(reconciled.standing().owedStops())
        .extracting(TaskStop::trigger)
        .containsExactly(TaskStop.Trigger.ACCEPTANCE_FAILED);
  }
}
