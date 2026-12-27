package dev.jagt.orchestrator.service.plan;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanApprovalPlacementTest {

  private final StepRelay relay = mock(StepRelay.class);
  private final CaseDoor door = mock(CaseDoor.class);

  @TempDir private Path root;

  private final ApprovedPlan plan = mock(ApprovedPlan.class);
  private final TaskState planned =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
          .gate(gb -> gb.planGate(PlanGate.REQUIRED))
          .build();
  private final StepRelay.Claim claim =
      new StepRelay.Claim(
          SessionStanding.of(planned), _ -> StandingClaims.Claimed.LANDED, _ -> true);
  private StateService state;

  @BeforeEach
  void putsPlanPendingTaskTheMasterAndTheHumanMayApprove() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-1", planned);
    when(plan.settle("ABC-1")).thenReturn(true);
    when(door.presses("ABC-1", "approve-plan")).thenReturn(true);
  }

  @Test
  void startsFreshSessionInTheNewPrimaryOfTaskItsApprovalPlaced() {
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.PLAN),
            anyString(),
            eq(StepRelay.Delivery.UNDER_FRESH),
            any(SessionStanding.class)))
        .thenReturn(true);

    boolean told =
        new PlanApproval(state, relay, mock(StepStanding.class), door, plan)
            .approve("ABC-1", "The human read plan.md");

    assertThat(told).isTrue();
    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            eq(StepRelay.Delivery.CONTEXT),
            any(SessionStanding.class));
  }

  @Test
  void startsFreshSessionInTheNewPrimaryWhereTheMasterApprovedAndPlacedTheTask() {
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.PLAN),
            anyString(),
            eq(StepRelay.Delivery.UNDER_FRESH),
            any(StepRelay.Claim.class)))
        .thenReturn(true);
    boolean told =
        new PlanApproval(state, relay, mock(StepStanding.class), door, plan)
            .approve("ABC-1", "The Master read plan.md", claim);

    assertThat(told).isTrue();
    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            eq(StepRelay.Delivery.CONTEXT),
            any(StepRelay.Claim.class));
  }

  @Test
  void opensTheGateOnlyInTheClaimsWriteWhereTheMasterToldTheSession() {
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.PLAN),
            anyString(),
            eq(StepRelay.Delivery.UNDER_FRESH),
            any(StepRelay.Claim.class)))
        .thenReturn(true);

    new PlanApproval(state, relay, mock(StepStanding.class), door, plan)
        .approve("ABC-1", "The Master read plan.md", claim);

    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.REQUIRED);
  }

  @Test
  void opensTheGateWhereTheMasterToldNoSession() {
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.PLAN),
            anyString(),
            eq(StepRelay.Delivery.UNDER_FRESH),
            any(StepRelay.Claim.class)))
        .thenReturn(false);

    new PlanApproval(state, relay, mock(StepStanding.class), door, plan)
        .approve("ABC-1", "The Master read plan.md", claim);

    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
  }

  @Test
  void checksTheClaimsStandingBeforeTheMasterApproves() {
    StepStanding standing = mock(StepStanding.class);

    new PlanApproval(state, relay, standing, door, plan)
        .approve("ABC-1", "The Master read plan.md", claim);

    verify(standing).requireStanding("ABC-1", Step.PLAN, claim);
  }

  @Test
  void checksNoStandingWhereTheHumanApproves() {
    StepStanding standing = mock(StepStanding.class);

    new PlanApproval(state, relay, standing, door, plan).approve("ABC-1", "The human read plan.md");

    verify(standing, never())
        .requireStanding(anyString(), any(Step.class), any(StepRelay.Claim.class));
  }

  @Test
  void leavesTheGateShutAndTellsNoSessionWhereThePlanNamesWhatJagtCannotPlace() {
    when(plan.settle("ABC-1")).thenThrow(new Unplaceable(List.of("billing"), List.of()));

    assertThatThrownBy(() ->
            new PlanApproval(state, relay, mock(StepStanding.class), door, plan)
                .approve("ABC-1", "The human read plan.md"))
        .isInstanceOf(Unplaceable.class);

    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.REQUIRED);
    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            any(StepRelay.Delivery.class),
            any(SessionStanding.class));
  }

  @Test
  void tellsTheCallerWhereTheFreshSessionWasNotToldTheStartOnThePlan() {
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.PLAN),
            anyString(),
            eq(StepRelay.Delivery.UNDER_FRESH),
            any(SessionStanding.class)))
        .thenReturn(false);

    boolean told =
        new PlanApproval(state, relay, mock(StepStanding.class), door, plan)
            .approve("ABC-1", "The human read plan.md");

    assertThat(told).isFalse();
  }

  @Test
  void tellsTheMasterWhereTheFreshSessionWasNotToldTheStartOnThePlan() {
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.PLAN),
            anyString(),
            eq(StepRelay.Delivery.UNDER_FRESH),
            any(StepRelay.Claim.class)))
        .thenReturn(false);
    boolean told =
        new PlanApproval(state, relay, mock(StepStanding.class), door, plan)
            .approve("ABC-1", "The Master read plan.md", claim);

    assertThat(told).isFalse();
  }
}
