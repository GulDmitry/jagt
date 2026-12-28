package dev.jagt.orchestrator.service.plan;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanApprovalClaimTest {

  private final StepRelay relay = mock(StepRelay.class);
  private final StepStanding standing = mock(StepStanding.class);
  private final CaseDoor door = mock(CaseDoor.class);
  private final ApprovedPlan plan = mock(ApprovedPlan.class);
  private final StepRelay.Claim claim =
      new StepRelay.Claim(SessionStanding.ABSENT, _ -> StandingClaims.Claimed.LANDED, _ -> true);

  @TempDir private Path root;

  private StateService state;

  @BeforeEach
  void putsPlanPendingTask() {
    state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planGate(PlanGate.REQUIRED))
            .build());
    when(door.presses("ABC-1", "approve-plan")).thenReturn(true);
  }

  @Test
  void requiresTheTaskToStandWhereTheClaimReadItBeforeApproving() {
    new PlanApproval(state, relay, standing, door, plan).approve("ABC-1", "The human", claim);

    verify(standing).requireStanding("ABC-1", Step.PLAN, claim);
  }

  @Test
  void checksNoStandingWhereNoClaimIsGiven() {
    new PlanApproval(state, relay, standing, door, plan).approve("ABC-1", "The human");

    verify(standing, never())
        .requireStanding(anyString(), any(Step.class), any(StepRelay.Claim.class));
  }

  @Test
  void leavesTheGateToTheClaimWriteWhereTheSessionWasTold() {
    when(relay.relay(
            anyString(),
            any(Step.class),
            anyString(),
            any(StepRelay.Delivery.class),
            any(StepRelay.Claim.class)))
        .thenReturn(true);

    boolean told =
        new PlanApproval(state, relay, standing, door, plan).approve("ABC-1", "The human", claim);

    assertThat(told).isTrue();
    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.REQUIRED);
  }

  @Test
  void opensTheGateItselfWhereTheClaimedSessionWasNotTold() {
    when(relay.relay(
            anyString(),
            any(Step.class),
            anyString(),
            any(StepRelay.Delivery.class),
            any(StepRelay.Claim.class)))
        .thenReturn(false);

    boolean told =
        new PlanApproval(state, relay, standing, door, plan).approve("ABC-1", "The human", claim);

    assertThat(told).isFalse();
    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
  }

  @Test
  void opensTheGateAndThePartsWithoutTellingAnySessionWhereThePlanIsComposed() {
    when(plan.composed("ABC-1")).thenReturn(true);

    boolean told =
        new PlanApproval(state, relay, standing, door, plan).approve("ABC-1", "The human", claim);

    assertThat(told).isTrue();
    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
    verify(plan).openParts("ABC-1");
    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            any(StepRelay.Delivery.class),
            any(StepRelay.Claim.class));
  }

  @Test
  void opensNoPartsWhereThePlanIsNotComposed() {
    new PlanApproval(state, relay, standing, door, plan).approve("ABC-1", "The human");

    verify(plan, never()).openParts(anyString());
  }
}
