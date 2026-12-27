package dev.jagt.orchestrator.service.plan;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.plan.TestTrackerPlanTaskBuilder.trackerPlanTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanApprovalTest {

  private final StepRelay relay = mock(StepRelay.class);
  private final CaseDoor door = mock(CaseDoor.class);
  private final ApprovedPlan plan = mock(ApprovedPlan.class);

  @TempDir private Path root;

  private StateService state;
  private PlanApproval approval;

  @BeforeEach
  void putsPlanPendingTask() {
    state = stateService().withRoot(root).build();
    approval = new PlanApproval(state, relay, mock(StepStanding.class), door, plan);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planGate(PlanGate.REQUIRED))
            .build());
  }

  @Test
  void opensThePlanGateAndTellsTheSessionToStartOnThePlan() {
    when(door.presses("ABC-1", "approve-plan")).thenReturn(true);
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.PLAN),
            anyString(),
            eq(StepRelay.Delivery.CONTEXT),
            any(SessionStanding.class)))
        .thenReturn(true);

    boolean told = approval.approve("ABC-1", "The human read plan.md");

    assertThat(told).isTrue();
    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
    verify(plan).settle("ABC-1");
    verify(relay)
        .relay(
            "ABC-1",
            Step.PLAN,
            "The human read plan.md: the plan holds.",
            StepRelay.Delivery.CONTEXT,
            SessionStanding.of(state.task("ABC-1").orElseThrow()));
  }

  @Test
  void opensThePartsOfComposedPlanAndTellsTheCallerWithoutRelayingToTheSession() {
    when(door.presses("ABC-1", "approve-plan")).thenReturn(true);
    when(plan.composed("ABC-1")).thenReturn(true);

    boolean told = approval.approve("ABC-1", "The human read plan.md");

    assertThat(told).isTrue();
    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
    verify(plan).openParts("ABC-1");
  }

  @Test
  void opensNoPartsOfPlanThatIsNotComposed() {
    when(door.presses("ABC-1", "approve-plan")).thenReturn(true);

    approval.approve("ABC-1", "The human read plan.md");

    verify(plan, never()).openParts(anyString());
  }

  @Test
  void tellsTheCallerWhereTheSessionWasNotToldTheStartOnThePlan() {
    when(door.presses("ABC-1", "approve-plan")).thenReturn(true);
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.PLAN),
            anyString(),
            eq(StepRelay.Delivery.CONTEXT),
            any(SessionStanding.class)))
        .thenReturn(false);

    boolean told = approval.approve("ABC-1", "The human read plan.md");

    assertThat(told).isFalse();
  }

  @Test
  void leavesThePlanGateClosedWhereNoMasterCaseAllowsTheApproval() {

    boolean told = approval.approve("ABC-1", "The human read plan.md");

    assertThat(told).isFalse();
    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.REQUIRED);
    verify(plan, never()).settle(anyString());
    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            any(StepRelay.Delivery.class),
            any(SessionStanding.class));
  }

  @Test
  void refusesTheMasterApprovalOfPlanNotHeadedSoundOnTrackerTask() {
    state.putTask("ABC-2", trackerPlanTask().build());
    when(door.presses("ABC-2", "approve-plan")).thenReturn(true);
    when(plan.sound("ABC-2")).thenReturn(false);

    assertThatThrownBy(() ->
            OriginContext.as(ActionOrigin.MASTER, () -> approval.approve("ABC-2", "The Master")))
        .isInstanceOf(Refusal.class)
        .extracting(refusal -> ((Refusal) refusal).code())
        .isEqualTo(Refusal.Code.NOT_AVAILABLE);
    assertThat(state.task("ABC-2").orElseThrow().gate().planGate()).isEqualTo(PlanGate.CLOSED);
    verify(plan, never()).settle("ABC-2");
  }

  @Test
  void letsTheMasterApprovePlanHeadedSoundOnTrackerTask() {
    state.putTask("ABC-2", trackerPlanTask().build());
    when(door.presses("ABC-2", "approve-plan")).thenReturn(true);
    when(plan.sound("ABC-2")).thenReturn(true);

    OriginContext.as(ActionOrigin.MASTER, () -> approval.approve("ABC-2", "The Master"));

    assertThat(state.task("ABC-2").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
  }

  @Test
  void letsTheHumanApprovePlanNotHeadedSoundOnTrackerTask() {
    state.putTask("ABC-2", trackerPlanTask().build());
    when(door.presses("ABC-2", "approve-plan")).thenReturn(true);
    when(plan.sound("ABC-2")).thenReturn(false);

    OriginContext.as(ActionOrigin.BOARD, () -> approval.approve("ABC-2", "The human"));

    assertThat(state.task("ABC-2").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
  }
}
