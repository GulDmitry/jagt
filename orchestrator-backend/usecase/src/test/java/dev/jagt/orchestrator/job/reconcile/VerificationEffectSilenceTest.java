package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.VerificationBeat;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class VerificationEffectSilenceTest {

  @TempDir private Path root;

  static Stream<Arguments> silences() {
    return Stream.of(
        argumentSet("a verification lost to a restart waits for its next run", 11, 0, 0),
        argumentSet("a verification silent twice hands back naming it did not run", 11, 11, 1),
        argumentSet("a verification within its deadline is left alone", 9, 0, 0));
  }

  @ParameterizedTest
  @MethodSource("silences")
  void verificationSilentTwicePastItsDeadlineHandsBackNamingItDidNotRun(
      int firstMinutes, int secondMinutes, int handBacks) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    FakeClock clock = new FakeClock();
    state.reduce("ABC-42", (_, task) -> VerificationBeat.started(task, clock.millis()));
    long since = state.task("ABC-42").orElseThrow().standing().statusSince();
    AgentStatusReports statusReports = mock(AgentStatusReports.class);
    var stops = taskStops().withRoot(root).build(state, clock);
    ReconcileEffects effects =
        reconcileEffects(state)
            .build(
                List.of(
                    new VerificationEffect(
                        mock(Verification.class),
                        stops,
                        statusReports,
                        state,
                        mock(StandingClaims.class))),
                stops);
    Reconciliations flow = flowReports().reconciliations(state, clock);
    Budgets budgets = Budgets.uniform(Duration.ofMinutes(10));
    clock.advance(Duration.ofMinutes(firstMinutes));
    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        since);
    clock.advance(Duration.ofMinutes(secondMinutes));

    effects.apply(
        "ABC-42",
        flow.reconcile("ABC-42", budgets, ConfigFile.defaults().arbiter().profile(), () -> false)
            .decision(),
        since);

    verify(statusReports, times(handBacks))
        .verified(eq(true), contains("verification did not run"), eq("ABC-42"));
  }
}
