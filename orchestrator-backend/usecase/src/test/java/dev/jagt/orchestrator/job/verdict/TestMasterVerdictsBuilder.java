package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.verdict.TestMasterClaimsBuilder.masterClaims;
import static dev.jagt.orchestrator.job.verdict.TestReviewPendingTaskBuilder.reviewPendingTask;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import lombok.With;

@With
public record TestMasterVerdictsBuilder(Path root) {

  public static TestMasterVerdictsBuilder masterVerdicts() {
    return new TestMasterVerdictsBuilder(Path.of("/state"));
  }

  public StepRelay relay(StateService state, SessionRelay sessions, SessionTyping typing)
      throws IOException {
    rolesRoot().withRoot(root).build();
    return stepRelay().withRoot(root).build(state, sessions, typing, new FakeClock());
  }

  public MasterVerdicts verdicts(
      StepRelay relay,
      MasterShip ship,
      StateService state,
      MasterDecisions decisions,
      AgentStatusReports statusReports) {
    return new MasterVerdicts(
        relay, ship, masterClaims().build(state, new FakeClock(), statusReports), decisions);
  }

  public ConfigFile.ArbiterConfig acting() {
    return new ConfigFile.ArbiterConfig("act", null, null, null, null);
  }

  public ConfigFile.ArbiterConfig judging() {
    return new ConfigFile.ArbiterConfig("judge", null, null, null, null);
  }

  public TaskState reviewPending() {
    return reviewPendingTask().build(root);
  }
}
