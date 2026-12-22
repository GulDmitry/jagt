package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.review.TestVerifyJobBuilder.verifyJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.StepBeat;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VerifyJobCommandFailureTest {

  @TempDir private Path root;

  private StateService state;
  private VerifyJob job;
  private Verification verification;
  private AgentStatusReports statusReports;
  private StepRelay relay;

  @BeforeEach
  void commandFailingOverAnEmptyState() {
    verification = mock(Verification.class);
    statusReports = mock(AgentStatusReports.class);
    relay = mock(StepRelay.class);
    state = stateService().withRoot(root).build();
    job = verifyJob().withRoot(root).build(state, verification, statusReports, relay);
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    when(verification.failures(any(), any()))
        .thenReturn(List.of("[proj] `./gradlew test` exited 1\nBUILD FAILED"));
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.VERIFY),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class)))
        .thenReturn(true);
  }

  @Test
  void runsTheCheckOnceMoreOnTheTreeItFailedOnAndRecordsTheNewOutputWithoutRelaying() {
    when(verification.key(any())).thenReturn(Optional.of("tree-1"));
    when(verification.failures(any(), any()))
        .thenReturn(List.of("[proj] `./gradlew test` exited 1\nfirst"))
        .thenReturn(List.of("[proj] `./gradlew test` exited 1\nsecond"));
    job.runOn(state.tasks());

    job.runOn(state.tasks());

    verify(verification, times(2)).failures(any(), any());
    verify(relay, times(1))
        .relay(
            eq("ABC-1"),
            eq(Step.VERIFY),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
    verify(statusReports, never()).verified(eq(true), any(), any());
    assertThat(state.task("ABC-1").orElseThrow().work().stop()).isNull();
    assertThat(
            state
                .task("ABC-1")
                .orElseThrow()
                .round()
                .toldOrNone()
                .valueOf(ToldOnce.Kind.VERIFY_OUTPUT))
        .contains("second");
    assertThat(state.task("ABC-1").orElseThrow().standing().beats())
        .extractingByKey("VERIFICATION")
        .extracting(StepBeat::reds)
        .isEqualTo(1);
  }

  @Test
  void handsBackAsUsualWhenTheCheckPassesOnTheTreeItFailedOn() {
    when(verification.key(any())).thenReturn(Optional.of("tree-1"));
    when(verification.failures(any(), any()))
        .thenReturn(List.of("[proj] `npm test` exited 1\nCannot find module"))
        .thenReturn(List.of());
    when(verification.probed(any(), any(), any())).thenReturn(List.of());
    job.runOn(state.tasks());

    job.runOn(state.tasks());

    verify(statusReports).verified(true, "verified", "ABC-1");
    assertThat(state.task("ABC-1").orElseThrow().work().stop()).isNull();
  }

  @Test
  void runsNoThirdTimeWhileTheStopOfTheRepeatedRedIsPending() {
    when(verification.key(any())).thenReturn(Optional.of("tree-1"));
    job.runOn(state.tasks());
    job.runOn(state.tasks());

    job.runOn(state.tasks());

    verify(verification, times(2)).failures(any(), any());
  }

  @Test
  void listsTheCheckUnverifiedAndStopsNothingWhenTheRegistryRejectsItsTokenTwice() {
    when(verification.key(any())).thenReturn(Optional.of("tree-1"));
    when(verification.failures(any(), any()))
        .thenReturn(
            List.of(
                "[proj] `./gradlew test` exited 1\nCould not resolve com.example:lib."
                    + " Received status code 401 from server: Unauthorized"));
    job.runOn(state.tasks());

    job.runOn(state.tasks());

    assertThat(state.task("ABC-1").orElseThrow().checks().unverified())
        .containsExactly("[proj] `./gradlew test` exited 1");
    assertThat(state.task("ABC-1").orElseThrow().work().stop()).isNull();
    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
    verify(statusReports, never()).verified(eq(false), any(), any());
  }

  @Test
  void listsTheCheckUnverifiedNamingTheToolErrorWhenTheBuildToolCrashedOnItsOwnFiles() {
    when(verification.key(any())).thenReturn(Optional.of("tree-1"));
    when(verification.failures(any(), any()))
        .thenReturn(
            List.of(
                "[proj] `./gradlew test` exited 1\n"
                    + "> java.nio.file.NoSuchFileException: /wt/build/test-results/x.bin"));

    job.runOn(state.tasks());

    var task = state.task("ABC-1").orElseThrow();
    assertThat(task.checks().unverified())
        .containsExactly(
            "[proj] `./gradlew test` exited 1: java.nio.file.NoSuchFileException:"
                + " /wt/build/test-results/x.bin");
    assertThat(state.task("ABC-1").orElseThrow().work().stop()).isNull();
    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
    verify(statusReports).verified(eq(true), any(), eq("ABC-1"));
  }

  @Test
  void relaysTestOutputMentioningForbiddenCodeAsFailureWhenNoLineFetchesFromTheRegistry() {
    when(verification.key(any())).thenReturn(Optional.of("tree-1"));
    when(verification.failures(any(), any()))
        .thenReturn(
            List.of("[proj] `./gradlew test` exited 1\nPaymentTest: expected 200 but was 403"));

    job.runOn(state.tasks());

    verify(relay)
        .relay(
            eq("ABC-1"),
            eq(Step.VERIFY),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
    assertThat(state.task("ABC-1").orElseThrow().checks().unverified()).isEmpty();
  }

  @Test
  void relaysTheSecondRepositorysFailureWhileTheFirstRepositorysRegistryRejectsItsToken() {
    when(verification.key(any())).thenReturn(Optional.of("tree-1"));
    when(verification.failures(any(), any()))
        .thenReturn(
            List.of(
                "[api] `./gradlew test` exited 1\nCould not resolve com.example:lib."
                    + " Received status code 401 from server: Unauthorized",
                "[web] `npm test` exited 1\n2 tests failed"));

    job.runOn(state.tasks());

    verify(relay)
        .relay(
            eq("ABC-1"),
            eq(Step.VERIFY),
            contains("[web] `npm test` exited 1"),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
  }

  @Test
  void verifiesChangedTreeAgainAfterFailedVerification() {
    when(verification.key(any()))
        .thenReturn(Optional.of("tree-1"))
        .thenReturn(Optional.of("tree-2"));
    job.runOn(state.tasks());

    job.runOn(state.tasks());

    verify(verification, times(2)).failures(any(), any());
    verify(relay, times(2))
        .relay(
            eq("ABC-1"),
            eq(Step.VERIFY),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
  }

  @Test
  void keepsTaskStoppedAtItsRoundCeilingInVerifyingInsteadOfReportingTheRunFailed() {
    TaskStop ceiling = new TaskStop(TaskStop.Trigger.ROUNDS, 5, "verify sent 3 rounds running");
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.VERIFY),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class)))
        .thenAnswer(_ -> {
          state.updateTask("ABC-1", task -> task.withWork(w -> w.withStop(ceiling)));
          return false;
        });

    job.runOn(state.tasks());

    verify(statusReports, never()).verified(eq(false), any(), any());
  }
}
