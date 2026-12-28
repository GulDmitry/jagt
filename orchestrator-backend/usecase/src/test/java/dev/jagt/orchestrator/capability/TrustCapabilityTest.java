package dev.jagt.orchestrator.capability;

import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.TrustedGitState;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TrustCapabilityTest {

  private final TrustedGitState trusted = mock(TrustedGitState.class);
  private final StepRelay relay = mock(StepRelay.class);
  private final StepStanding stepStanding = mock(StepStanding.class);

  @Test
  void trustsTheGitStateOfTheTaskAsItStandsAndSaysSo() {
    Outcome outcome = new TrustCapability(trusted, relay, stepStanding).run("ABC-1");

    verify(trusted).trust("ABC-1");
    assertThat(outcome.message())
        .isEqualTo("trust ABC-1: its git config and hooks are trusted as they are now");
  }

  @Test
  void tellsTheSessionToGoOnWhereItWaitedOnTheTrust() {
    SessionStanding read = new SessionStanding(TaskStatus.IN_PROGRESS, "", 0, 0);
    when(trusted.trust("ABC-1")).thenReturn(true);
    when(stepStanding.standing("ABC-1")).thenReturn(read);
    when(relay.relay(
            "ABC-1", Step.ANSWERED, TrustCapability.TRUSTED, StepRelay.Delivery.CONTEXT, read))
        .thenReturn(true);

    Outcome outcome = new TrustCapability(trusted, relay, stepStanding).run("ABC-1");

    assertThat(outcome.message()).endsWith("; its session is told to go on");
  }

  @Test
  void tellsTheSessionBelowTheInstructionItStillWorksOn() {
    SessionStanding read = new SessionStanding(TaskStatus.SHIPPING, "", 0, 0);
    when(trusted.trust("ABC-1")).thenReturn(true);
    when(stepStanding.standing("ABC-1")).thenReturn(read);
    when(relay.relay(
            "ABC-1", Step.ANSWERED_UNDER, TrustCapability.TRUSTED, StepRelay.Delivery.UNDER, read))
        .thenReturn(true);

    Outcome outcome = new TrustCapability(trusted, relay, stepStanding).run("ABC-1");

    assertThat(outcome.message()).endsWith("; its session is told to go on");
  }

  @ParameterizedTest
  @EnumSource(names = {"IN_PROGRESS", "SHIPPING"})
  void saysNothingOfTheSessionWhereTheRelayWasRefused(TaskStatus status) {
    SessionStanding read = new SessionStanding(status, "", 0, 0);
    when(trusted.trust("ABC-1")).thenReturn(true);
    when(stepStanding.standing("ABC-1")).thenReturn(read);

    Outcome outcome = new TrustCapability(trusted, relay, stepStanding).run("ABC-1");

    assertThat(outcome.message())
        .isEqualTo("trust ABC-1: its git config and hooks are trusted as they are now");
  }

  @Test
  void tellsNoSessionWhereNoneWaitedOnTheTrust() {
    new TrustCapability(trusted, relay, stepStanding).run("ABC-1");

    verifyNoInteractions(relay);
  }

  @Test
  void keepsTheTaskGoingWhereTheHumanTrustsWhileThePlanWaitsOnTheQuestion(@TempDir Path root)
      throws IOException {
    rolesRoot().withRoot(root).build();
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
            .standing(sb -> sb.report(AgentReport.QUESTION))
            .build());
    StepRelay real =
        stepRelay()
            .withRoot(root)
            .build(state, mock(SessionRelay.class), mock(SessionTyping.class), new FakeClock());
    StepStanding standing = stepRelay().withRoot(root).standing(state, new FakeClock());
    when(trusted.trust("ABC-42")).thenReturn(true);

    Outcome outcome =
        OriginContext.as(
            ActionOrigin.BOARD, () -> new TrustCapability(trusted, real, standing).run("ABC-42"));

    assertThat(outcome.message()).endsWith("; its session is told to go on");
    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
  }
}
