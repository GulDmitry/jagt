package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterPlanVerdictsBuilder.masterPlanVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.plan.ApprovedPlan;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterPlanVerdictsKeptByHumanTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private MasterDecisions decisions;
  private ConfigFile.ArbiterConfig acting;
  private ConfigFile.ArbiterConfig actingNoKeepList;
  private ConfigFile.ArbiterConfig keepingPlan;
  private MasterVerdict planHolds;
  private StateService state;
  private MasterPlanVerdicts verdicts;
  private TaskState plainPlan;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    TestMasterPlanVerdictsBuilder plans = masterPlanVerdicts().withRoot(root);
    acting = plans.acting();
    actingNoKeepList = plans.actingNoKeepList();
    keepingPlan = plans.keepingPlan();
    planHolds = plans.planHolds();
    state = stateService().withRoot(root).build();
    plainPlan = plans.plainPlan();
    verdicts =
        plans.build(
            state,
            sessions,
            mock(SessionTyping.class),
            mock(ApprovedPlan.class),
            decisions,
            mock(AgentStatusReports.class));
  }

  @Test
  void leavesPlanAskedForInPlanModeForTheHumanThoughTheMasterMayApprovePlans() throws Exception {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planGate(PlanGate.REQUIRED))
            .build();
    state.putTask("ABC-1", planned);

    boolean moved = verdicts.holds("ABC-1", planned, planHolds, acting);

    assertThat(moved).isFalse();
    assertThat(state.task("ABC-1").orElseThrow())
        .returns(TaskStatus.PLAN_PENDING, taskState -> taskState.standing().status())
        .returns(PlanGate.REQUIRED, taskState -> taskState.gate().planGate());
  }

  @Test
  void leavesPlanNotHeadedSoundOfTrackerTaskForTheHumanWhenTheMasterFindsItHolds()
      throws Exception {
    TaskState tracked =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .ticket(tb -> tb.openedBy(ActionOrigin.TRACKER))
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build();
    state.putTask("ABC-1", tracked);

    boolean moved = verdicts.holds("ABC-1", tracked, planHolds, acting);

    assertThat(moved).isFalse();
    assertThat(state.task("ABC-1").orElseThrow())
        .returns(TaskStatus.PLAN_PENDING, taskState -> taskState.standing().status())
        .returns(PlanGate.CLOSED, taskState -> taskState.gate().planGate());
    verify(sessions, never()).writeTaskContext(anyString(), anyString());
  }

  @Test
  void leavesPlanThatHoldsForTheHumanWhoKeptThatStep() throws Exception {
    state.putTask("ABC-1", plainPlan);

    boolean moved = verdicts.holds("ABC-1", plainPlan, planHolds, keepingPlan);

    assertThat(moved).isFalse();
    verify(sessions, never()).writeTaskContext(anyString(), anyString());
  }

  @Test
  void recordsThePlanTheMasterMayNotApproveSoItIsNotReadAgain() throws Exception {
    state.putTask("ABC-1", plainPlan);

    verdicts.holds("ABC-1", plainPlan, planHolds, keepingPlan);

    assertThat(decisions.settled(plainPlan, planHolds.round())).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
    "plan, replan, false, false",
    "plan, replan, true, false",
    "plan, none, true, true",
    "plan, none, false, false",
    "none, replan, false, true",
    "none, replan, true, false"
  })
  void approvesPlanOnlyWhereMineKeepsTheRightOfThePlanThatWaits(
      String first, String later, boolean laterPlan, boolean moved) throws Exception {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planApproved(laterPlan))
            .build();
    state.putTask("ABC-1", planned);
    ConfigFile.ArbiterConfig mine =
        new ConfigFile.ArbiterConfig("act", null, null, List.of(first, later), null);

    assertThat(verdicts.holds("ABC-1", planned, planHolds, mine)).isEqualTo(moved);
  }

  @Test
  void leavesLaterPlanForTheHumanWhileMineIsUnset() throws Exception {
    TaskState later =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planApproved(true))
            .build();
    state.putTask("ABC-1", later);

    boolean moved = verdicts.holds("ABC-1", later, planHolds, actingNoKeepList);

    assertThat(moved).isFalse();
  }
}
