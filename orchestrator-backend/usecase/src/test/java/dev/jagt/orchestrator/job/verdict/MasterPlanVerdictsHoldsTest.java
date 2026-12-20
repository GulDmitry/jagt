package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterPlanVerdictsBuilder.masterPlanVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.plan.ApprovedPlan;
import dev.jagt.orchestrator.service.plan.Unplaceable;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterPlanVerdictsHoldsTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private ApprovedPlan plan;
  private ConfigFile.ArbiterConfig acting;
  private MasterVerdict planHolds;
  private StateService state;
  private MasterPlanVerdicts verdicts;
  private TaskState plainPlan;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    plan = mock(ApprovedPlan.class);
    TestMasterPlanVerdictsBuilder plans = masterPlanVerdicts().withRoot(root);
    acting = plans.acting();
    planHolds = plans.planHolds();
    state = stateService().withRoot(root).build();
    plainPlan = plans.plainPlan();
    verdicts =
        plans.build(
            state,
            sessions,
            mock(SessionTyping.class),
            plan,
            new MasterDecisions(mock(WorktreeChanges.class)),
            mock(AgentStatusReports.class));
  }

  @Test
  void startsTheSessionOnPlanTheMasterFoundHolds() throws Exception {
    state.putTask("ABC-1", plainPlan);

    boolean moved = verdicts.holds("ABC-1", plainPlan, planHolds, acting);

    assertThat(moved).isTrue();
    assertThat(state.task("ABC-1").orElseThrow())
        .returns(TaskStatus.IN_PROGRESS, taskState -> taskState.standing().status())
        .returns("master: the plan holds", taskState -> taskState.standing().message());
  }

  @Test
  void returnsToTheSessionPlanNamingProjectJagtLacksInsteadOfAskingTheHuman() throws Exception {
    TaskState planned =
        TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
            .repos(List.of(TaskRepo.of(null, root.toString())))
            .ticket(tb -> tb.alias("a1"))
            .build();
    state.putTask("ABC-1", planned);
    when(plan.settle("ABC-1")).thenThrow(new Unplaceable(List.of("billing"), List.of("api")));

    boolean moved = verdicts.holds("ABC-1", planned, planHolds, acting);

    assertThat(moved).isTrue();
    assertThat(state.task("ABC-1").orElseThrow())
        .returns(AgentReport.PLAIN, taskState -> taskState.standing().report())
        .returns(true, taskState -> taskState.placement().unplaced());
    verify(sessions)
        .writeTaskContext(
            eq("ABC-1"), contains("billing, which jagt cannot place; registered: api"));
  }

  @Test
  void opensTheGateOfAnAutoplannedTaskWhenTheMasterFindsThePlanHolds() throws Exception {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build();
    state.putTask("ABC-1", planned);

    verdicts.holds("ABC-1", planned, planHolds, acting);

    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
  }
}
