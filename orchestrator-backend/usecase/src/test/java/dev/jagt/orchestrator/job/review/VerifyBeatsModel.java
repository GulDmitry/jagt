package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.job.review.TestVerifyJobBuilder.verifyJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;

final class VerifyBeatsModel {

  private VerifyBeatsModel() {}

  static Decision decisionAfterTheRunOf(Path root, FakeClock clock, Verification verification) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    VerifyJob job =
        verifyJob()
            .build(
                state, verification, mock(AgentStatusReports.class), mock(StepRelay.class), clock);
    job.runOn(state.tasks());
    return flowReports()
        .reconciliations(state, clock)
        .reconcile(
            "ABC-42", Budgets.uniform(Duration.ofMinutes(21)), Arbiter.Profile.OFF, () -> false)
        .decision();
  }
}
