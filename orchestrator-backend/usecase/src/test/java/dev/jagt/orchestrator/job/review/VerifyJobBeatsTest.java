package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.job.telemetry.TelemetryProperties;
import dev.jagt.orchestrator.job.telemetry.TelemetryRelay;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VerifyJobBeatsTest {

  @TempDir private Path root;

  @ParameterizedTest
  @ValueSource(longs = {0, 15})
  void runOfCommandsAndProbesEachTakingMostOfTheTimeoutIsNotTakenForSilent(long firstGap) {
    FakeClock clock = new FakeClock();
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    Verification verification = mock(Verification.class);
    when(verification.failures(any(), any()))
        .thenAnswer(call -> {
          Runnable beforeEach = call.getArgument(1);
          clock.advance(Duration.ofMinutes(firstGap));
          beforeEach.run();
          clock.advance(Duration.ofMinutes(15));
          beforeEach.run();
          clock.advance(Duration.ofMinutes(15));
          return List.of();
        });
    when(verification.probed(any(), any(), any()))
        .thenAnswer(call -> {
          Runnable beforeEach = call.getArgument(2);
          beforeEach.run();
          clock.advance(Duration.ofMinutes(15));
          beforeEach.run();
          clock.advance(Duration.ofMinutes(15));
          return List.of();
        });
    AgentStatusReports statusReports = mock(AgentStatusReports.class);
    VerifyJob job =
        new VerifyJob(
            state,
            verification,
            statusReports,
            new VerifyRounds(
                state,
                mock(StepRelay.class),
                statusReports,
                new TelemetryRelay(_ -> {}, new TelemetryProperties("none", List.of()), clock),
                clock),
            mock(TaskStacks.class));
    job.runOn(state.tasks());

    Decision decided =
        flowReports()
            .reconciliations(state, clock)
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(21)), Arbiter.Profile.OFF, () -> false)
            .decision();

    assertThat(decided).isEqualTo(new Decision.Stay());
  }
}
