package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.verdict.TestMasterClaimsBuilder.masterClaims;
import static dev.jagt.orchestrator.job.verdict.TestPlanApprovalBuilder.planApproval;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.plan.ApprovedPlan;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import lombok.With;

@With
public record TestMasterPlanVerdictsBuilder(Path root) {

  public static TestMasterPlanVerdictsBuilder masterPlanVerdicts() {
    return new TestMasterPlanVerdictsBuilder(Path.of("/state"));
  }

  public MasterPlanVerdicts build(
      StateService state,
      SessionRelay sessions,
      SessionTyping typing,
      ApprovedPlan plan,
      MasterDecisions decisions,
      AgentStatusReports statusReports)
      throws IOException {
    rolesRoot().withRoot(root).build();
    StepRelay relay = stepRelay().withRoot(root).build(state, sessions, typing, new FakeClock());
    return new MasterPlanVerdicts(
        relay,
        masterClaims().build(state, new FakeClock(), statusReports),
        decisions,
        planApproval().withRoot(root).build(state, relay, plan));
  }

  public ConfigFile.ArbiterConfig acting() {
    return new ConfigFile.ArbiterConfig("act", null, null, List.of(), null);
  }

  public ConfigFile.ArbiterConfig actingNoKeepList() {
    return new ConfigFile.ArbiterConfig("act", null, null, null, null);
  }

  public ConfigFile.ArbiterConfig keepingPlan() {
    return new ConfigFile.ArbiterConfig("act", null, null, List.of("plan"), null);
  }

  public MasterVerdict planHolds() {
    return new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 1, "");
  }

  public TaskState plainPlan() {
    return TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
  }
}
