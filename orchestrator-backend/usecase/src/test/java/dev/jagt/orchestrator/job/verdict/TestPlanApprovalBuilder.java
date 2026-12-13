package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.plan.ApprovedPlan;
import dev.jagt.orchestrator.service.plan.PlanApproval;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import lombok.With;

@With
public record TestPlanApprovalBuilder(Path root) {

  public static TestPlanApprovalBuilder planApproval() {
    return new TestPlanApprovalBuilder(Path.of("/state"));
  }

  public PlanApproval build(StateService state, StepRelay relay, ApprovedPlan plan) {
    return new PlanApproval(
        state,
        relay,
        stepRelay().withRoot(root).standing(state, new FakeClock()),
        caseDoor()
            .withRoot(root)
            .build(
                state, taskStops().withRoot(root).doors(state, new FakeClock()), new FakeClock()),
        plan);
  }
}
