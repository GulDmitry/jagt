package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;

import dev.jagt.orchestrator.config.role.RoleDefinitions;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import lombok.With;

@With
public record TestCheckerOutcomesBuilder(Path roleFile) {

  public static TestCheckerOutcomesBuilder checkerOutcomes() {
    return new TestCheckerOutcomesBuilder(Path.of("../../roles/acceptance/role.yml.dist"));
  }

  public CheckerOutcomes build(
      StepRelay relay, StandingClaims flow, StopDoors doors, StateService state) {
    return new CheckerOutcomes(RoleDefinitions.fromFile(roleFile), relay, flow, doors, state);
  }

  public CheckerOutcomes build(StepRelay relay, Path root, StateService state) {
    FakeClock clock = new FakeClock();
    return build(
        relay,
        flowReports().claims(state, clock),
        taskStops().withRoot(root).doors(state, clock),
        state);
  }
}
