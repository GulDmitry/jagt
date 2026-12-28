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
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.StepBeat;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JudgeRoundEffectTest {

  @TempDir private Path root;

  @Test
  void aClaimUnansweredPastItsCeilingIsUndoneAndClaimedOnceThenTheTurnIsTheHumans() {
    StateService state = stateService().withRoot(root).build();
    FakeClock clock = new FakeClock();
    FlowReports flow = flowReports().build(state, clock);
    StandingClaims claims = new StandingClaims(state, clock, flow);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    TaskState read = state.task("ABC-42").orElseThrow();
    long at = clock.millis();
    claims.reportWhileStanding(
        "ABC-42",
        read,
        TaskStatus.IN_PROGRESS,
        AgentReport.PLAIN,
        "reviewer: not ready; relayed",
        opened -> state.reducer().turns().relayed(opened, "round-not-ready", "digest", "", at));
    TaskState claimed = state.task("ABC-42").orElseThrow();
    final Turn first = claimed.work().turnOrNone();
    assertThat(claimed.standing().status()).isEqualTo(TaskStatus.IN_PROGRESS);
    assertThat(Objects.requireNonNull(claimed.standing().beats().get("JUDGE_ROUND")).attempts())
        .isZero();
    var stops = taskStops().withRoot(root).build(state, clock);
    ReconcileEffects effects =
        reconcileEffects(state).build(List.of(new JudgeRoundEffect(claims, state)), stops);
    Reconciliations reconciler = flowReports().reconciliations(state, clock);
    Budgets budgets = Budgets.uniform(Duration.ofMinutes(5));
    ArbiterConfig arbiter = ConfigFile.defaults().arbiter();

    clock.advance(Duration.ofMinutes(5));
    Decision retried =
        reconciler.reconcile("ABC-42", budgets, arbiter.profile(), () -> false).decision();
    effects.apply("ABC-42", retried, state.task("ABC-42").orElseThrow().standing().statusSince());

    assertThat(retried).isEqualTo(new Decision.Retry(new ProgressStep.JudgeRound()));
    TaskState again = state.task("ABC-42").orElseThrow();
    Turn second = again.work().turnOrNone();
    assertThat(second.id()).isNotEqualTo(first.id());
    assertThat(second.step()).isEqualTo("round-not-ready");
    assertThat(second.digest()).isEqualTo("digest");
    assertThat(Objects.requireNonNull(again.standing().beats().get("JUDGE_ROUND")))
        .extracting(StepBeat::attempts)
        .isEqualTo(1);

    clock.advance(Duration.ofMinutes(5));
    Decision ended =
        reconciler.reconcile("ABC-42", budgets, arbiter.profile(), () -> false).decision();
    effects.apply("ABC-42", ended, again.standing().statusSince());

    assertThat(ended).isInstanceOf(Decision.Land.class);
    assertThat(((Decision.Land) ended).step()).isEqualTo(new ProgressStep.JudgeRound());
    TaskState left = state.task("ABC-42").orElseThrow();
    assertThat(left.standing().status()).isEqualTo(TaskStatus.REVIEW_PENDING);
    assertThat(left.work().turnOrNone().digest()).isEmpty();
    assertThat(left.standing().claim()).isNull();
    assertThat(left.standing().beats()).doesNotContainKey("JUDGE_ROUND");
    assertThat(MasterPhase.of(left)).isEqualTo(MasterPhase.LEFT);
  }
}
