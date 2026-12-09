package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.verdict.TestMasterClaimsBuilder.masterClaims;
import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;

import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.plan.ApprovedPlan;
import dev.jagt.orchestrator.service.plan.PlanApproval;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import lombok.Getter;

@Getter
public final class FakeMasterPlanVerdictWorld {

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final SessionTyping typing = mock(SessionTyping.class);
  private final ApprovedPlan plan = mock(ApprovedPlan.class);
  private final MasterDecisions decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
  private final ConfigFile.ArbiterConfig acting =
      new ConfigFile.ArbiterConfig("act", null, null, List.of(), null);
  private final ConfigFile.ArbiterConfig actingNoKeepList =
      new ConfigFile.ArbiterConfig("act", null, null, null, null);
  private final ConfigFile.ArbiterConfig keepingPlan =
      new ConfigFile.ArbiterConfig("act", null, null, List.of("plan"), null);
  private final MasterVerdict planHolds =
      new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 1, "");
  private final StateService state;
  private final MasterPlanVerdicts verdicts;
  private final TaskState plainPlan;

  public FakeMasterPlanVerdictWorld(Path root) throws IOException {
    state = stateService().withRoot(root).build();
    CaseDoor door =
        caseDoor()
            .withRoot(root)
            .build(
                state, taskStops().withRoot(root).doors(state, new FakeClock()), new FakeClock());
    rolesRoot().withRoot(root).build();
    StepRelay relay = stepRelay().withRoot(root).build(state, sessions, typing, new FakeClock());
    MasterClaims claims = masterClaims().build(state, new FakeClock());
    plainPlan = TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
    verdicts =
        new MasterPlanVerdicts(
            relay,
            claims,
            decisions,
            new PlanApproval(
                state,
                relay,
                stepRelay().withRoot(root).standing(state, new FakeClock()),
                door,
                plan));
  }
}
