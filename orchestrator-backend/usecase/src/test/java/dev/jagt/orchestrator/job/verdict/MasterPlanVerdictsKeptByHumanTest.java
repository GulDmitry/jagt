package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.ConfigFile;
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

  private FakeMasterPlanVerdictWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterPlanVerdictWorld(root);
  }

  @Test
  void leavesPlanAskedForInPlanModeForTheHumanThoughTheMasterMayApprovePlans() throws Exception {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planGate(PlanGate.REQUIRED))
            .build();
    world.getState().putTask("ABC-1", planned);

    boolean moved =
        world.getVerdicts().holds("ABC-1", planned, world.getPlanHolds(), world.getActing());

    assertThat(moved).isFalse();
    assertThat(world.getState().task("ABC-1").orElseThrow())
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
    world.getState().putTask("ABC-1", tracked);

    boolean moved =
        world.getVerdicts().holds("ABC-1", tracked, world.getPlanHolds(), world.getActing());

    assertThat(moved).isFalse();
    assertThat(world.getState().task("ABC-1").orElseThrow())
        .returns(TaskStatus.PLAN_PENDING, taskState -> taskState.standing().status())
        .returns(PlanGate.CLOSED, taskState -> taskState.gate().planGate());
    verify(world.getSessions(), never()).writeTaskContext(anyString(), anyString());
  }

  @Test
  void leavesPlanThatHoldsForTheHumanWhoKeptThatStep() throws Exception {
    world.getState().putTask("ABC-1", world.getPlainPlan());

    boolean moved =
        world
            .getVerdicts()
            .holds("ABC-1", world.getPlainPlan(), world.getPlanHolds(), world.getKeepingPlan());

    assertThat(moved).isFalse();
    verify(world.getSessions(), never()).writeTaskContext(anyString(), anyString());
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
    world.getState().putTask("ABC-1", planned);
    ConfigFile.ArbiterConfig mine =
        new ConfigFile.ArbiterConfig("act", null, null, List.of(first, later), null);

    assertThat(world.getVerdicts().holds("ABC-1", planned, world.getPlanHolds(), mine))
        .isEqualTo(moved);
  }

  @Test
  void leavesLaterPlanForTheHumanWhileMineIsUnset() throws Exception {
    TaskState later =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planApproved(true))
            .build();
    world.getState().putTask("ABC-1", later);

    boolean moved =
        world
            .getVerdicts()
            .holds("ABC-1", later, world.getPlanHolds(), world.getActingNoKeepList());

    assertThat(moved).isFalse();
  }
}
