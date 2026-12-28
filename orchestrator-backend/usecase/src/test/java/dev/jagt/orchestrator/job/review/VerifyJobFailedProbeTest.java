package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.review.TestVerifyJobBuilder.verifyJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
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
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VerifyJobFailedProbeTest {

  @TempDir private Path root;

  private StateService state;
  private VerifyJob job;
  private Verification verification;
  private AgentStatusReports statusReports;
  private StepRelay relay;
  private Probe failed;

  @BeforeEach
  void jobOverStateWhereAnAcceptanceProbeFailedAndTheRunPassed() {
    verification = mock(Verification.class);
    statusReports = mock(AgentStatusReports.class);
    relay = mock(StepRelay.class);
    state = stateService().withRoot(root).build();
    job = verifyJob().withRoot(root).build(state, verification, statusReports, relay);
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    failed =
        Probe.specified(Probe.Kind.ARTIFACT, List.of("docs/guide.md"), 0)
            .probed(false, "no such file");
    when(verification.failures(any(), any())).thenReturn(List.of());
  }

  @Test
  void dropsFailedProbesWhenTheHumanShippedTheTaskMeanwhile() {
    when(verification.probed(eq("ABC-42"), any(), any()))
        .thenAnswer(_ -> {
          state.updateTask("ABC-42", task -> task.withStatus(TaskStatus.CI_POLLING, null, 5L));
          return List.of(failed);
        });

    job.runOn(state.tasks());

    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
    verify(statusReports, never()).verified(anyBoolean(), any(), any());
    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
    assertThat(state.task("ABC-42").orElseThrow().gate().probes()).isEmpty();
  }

  @Test
  void relaysFailedProbesWhileTheTaskIsStillOnTheRoundTheyWereTakenFor() {
    when(verification.probed(eq("ABC-42"), any(), any())).thenReturn(List.of(failed));

    job.runOn(state.tasks());

    verify(relay)
        .relay(
            "ABC-42",
            Step.PROBES,
            "artifact docs/guide.md — FAILED\nno such file",
            StepRelay.Delivery.ROUND,
            SessionStanding.of(state.task("ABC-42").orElseThrow()));
    verify(statusReports).verified(false, "plan probe failed; relayed", "ABC-42");
  }

  @Test
  void listsProbeUnverifiedNamingTheToolErrorInsteadOfRelayingWhereTheBuildToolCrashed() {
    Probe crashed =
        Probe.specified(Probe.Kind.COMMAND, List.of("./gradlew", "test"), 0)
            .probed(
                false, "exit 1\n> java.nio.file.NoSuchFileException: /wt/build/test-results/x.bin");
    when(verification.probed(eq("ABC-42"), any(), any())).thenReturn(List.of(crashed));

    job.runOn(state.tasks());

    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
    assertThat(state.task("ABC-42").orElseThrow().checks().unverified())
        .containsExactly(
            "command ./gradlew test: java.nio.file.NoSuchFileException:"
                + " /wt/build/test-results/x.bin");
    verify(statusReports).verified(true, "verified", "ABC-42");
  }

  @Test
  void probesAgainOnTheTreeItFailedOnAndRecordsTheNewProbeOutputWithoutRelaying() {
    Probe failedAgain =
        Probe.specified(Probe.Kind.ARTIFACT, List.of("docs/guide.md"), 0)
            .probed(false, "permission denied");
    when(verification.key(any())).thenReturn(Optional.of("tree-1"));
    when(relay.relay(
            eq("ABC-42"),
            eq(Step.PROBES),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class)))
        .thenReturn(true);
    when(verification.probed(eq("ABC-42"), any(), any()))
        .thenReturn(List.of(failed))
        .thenReturn(List.of(failedAgain));
    job.runOn(state.tasks());

    job.runOn(state.tasks());

    verify(verification, times(2)).probed(eq("ABC-42"), any(), any());
    verify(relay, times(1))
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
    assertThat(
            state
                .task("ABC-42")
                .orElseThrow()
                .round()
                .toldOrNone()
                .valueOf(ToldOnce.Kind.VERIFY_OUTPUT))
        .contains("permission denied");
  }
}
