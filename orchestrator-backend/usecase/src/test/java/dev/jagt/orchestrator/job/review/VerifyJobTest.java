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
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VerifyJobTest {

  @TempDir private Path root;

  private StateService state;
  private VerifyJob job;
  private Verification verification;
  private AgentStatusReports statusReports;
  private StepRelay relay;

  @BeforeEach
  void jobOverAnEmptyState() {
    verification = mock(Verification.class);
    statusReports = mock(AgentStatusReports.class);
    relay = mock(StepRelay.class);
    state = stateService().withRoot(root).build();
    job = verifyJob().withRoot(root).build(state, verification, statusReports, relay);
  }

  @Test
  void handsTheRoundToTheHumanOnceTheProjectsOwnCommandPassed() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    when(verification.failures(any(), any())).thenReturn(List.of());

    job.runOn(state.tasks());

    verify(statusReports).verified(true, "verified", "ABC-1");
    verify(relay, never())
        .relay(
            eq("ABC-1"),
            any(Step.class),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
  }

  @Test
  void sendsFailingRunBackToTheAgentWithItsOutputInsteadOfToTheHuman() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    when(verification.failures(any(), any()))
        .thenReturn(List.of("[proj] `./gradlew test` exited 1\nBUILD FAILED"));

    job.runOn(state.tasks());

    verify(relay)
        .relay(
            eq("ABC-1"),
            eq(Step.VERIFY),
            contains("BUILD FAILED"),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
    verify(statusReports).verified(false, "verification failed; relayed", "ABC-1");
    verify(statusReports, never()).verified(eq(true), any(), any());
  }

  @Test
  void runsNoProbeForQuestionAtVerifying() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .standing(sb -> sb.report(AgentReport.QUESTION))
            .build());

    job.runOn(state.tasks());

    verify(verification, never()).failures(any(), any());
    verify(relay, never())
        .relay(
            anyString(),
            any(Step.class),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
  }

  @Test
  void storesNoMoreOfFailedRunsOutputThanTheStopCanShowPlusOneCharToFlagTheCut() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    when(verification.key(any())).thenReturn(Optional.of("tree-1"));
    when(verification.failures(any(), any()))
        .thenReturn(List.of("a".repeat(4_001) + "b".repeat(5_999)));
    when(relay.relay(
            eq("ABC-1"),
            eq(Step.VERIFY),
            anyString(),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class)))
        .thenReturn(true);

    job.runOn(state.tasks());

    String stored =
        state.task("ABC-1").orElseThrow().round().toldOrNone().valueOf(ToldOnce.Kind.VERIFY_OUTPUT);
    assertThat(stored).isEqualTo("a".repeat(4_001));
  }

  @Test
  void leavesTaskNobodyIsVerifyingAlone() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    job.runOn(state.tasks());

    verify(verification, never()).failures(any(), any());
  }

  @Test
  void returnsTheRoundWithTheFailedProbeAsItsFindingAndRecordsEveryResult() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    Probe passed = Probe.specified(Probe.Kind.REF, List.of("main"), 0).probed(true, "exit 0");
    Probe failed =
        Probe.specified(Probe.Kind.ARTIFACT, List.of("docs/guide.md"), 0)
            .probed(false, "no such file");
    when(verification.failures(any(), any())).thenReturn(List.of());
    when(verification.probed(eq("ABC-1"), any(), any())).thenReturn(List.of(passed, failed));

    job.runOn(state.tasks());

    verify(relay)
        .relay(
            eq("ABC-1"),
            eq(Step.PROBES),
            eq("artifact docs/guide.md — FAILED\nno such file"),
            eq(StepRelay.Delivery.ROUND),
            any(SessionStanding.class));
    verify(statusReports).verified(false, "plan probe failed; relayed", "ABC-1");
    assertThat(state.task("ABC-1").orElseThrow().gate().probes()).containsExactly(passed, failed);
  }

  @Test
  void listsProbeUnverifiedAndHandsOnWhenItsRegistryRejectsTheToken() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    Probe rejected =
        Probe.specified(Probe.Kind.COMMAND, List.of("npm", "ci"), 0)
            .probed(
                false,
                "exit 1\nnpm error 403 Forbidden - GET https://registry.example.invalid/pkg");
    when(verification.failures(any(), any())).thenReturn(List.of());
    when(verification.probed(eq("ABC-1"), any(), any())).thenReturn(List.of(rejected));

    job.runOn(state.tasks());

    verify(statusReports).verified(true, "verified", "ABC-1");
    assertThat(state.task("ABC-1").orElseThrow().checks().unverified())
        .containsExactly("command npm ci");
  }
}
