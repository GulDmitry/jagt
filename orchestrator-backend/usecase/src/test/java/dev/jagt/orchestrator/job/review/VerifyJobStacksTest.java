package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.telemetry.TelemetryProperties;
import dev.jagt.orchestrator.job.telemetry.TelemetryRelay;
import dev.jagt.orchestrator.service.FakeWorktreeContainers;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Probe;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VerifyJobStacksTest {

  @TempDir private Path root;

  private StateService state;
  private Verification verification;
  private FakeWorktreeContainers containers;
  private VerifyJob job;

  @BeforeEach
  void jobOverAnEmptyState() {
    verification = mock(Verification.class);
    containers = new FakeWorktreeContainers();
    state = stateService().withRoot(root).build();
    AgentStatusReports statusReports = mock(AgentStatusReports.class);
    job =
        new VerifyJob(
            state,
            verification,
            statusReports,
            new VerifyRounds(
                state,
                mock(StepRelay.class),
                statusReports,
                new TelemetryRelay(
                    _ -> {},
                    new TelemetryProperties("none", List.of()),
                    Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC)),
                Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC)),
            new TaskStacks(containers));
  }

  @Test
  void stopsTheTasksStacksOnceTheVerificationPassed() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt/a", TaskStatus.VERIFYING).build());
    when(verification.failures(any(), any())).thenReturn(List.of());

    job.runOn(state.tasks());

    assertThat(containers.recorded().suspended()).containsExactly(Path.of("/wt/a"));
  }

  @Test
  void stopsTheTasksStacksWhenTheProjectsCommandFailed() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt/a", TaskStatus.VERIFYING).build());
    when(verification.failures(any(), any())).thenReturn(List.of("[proj] exited 1"));

    job.runOn(state.tasks());

    assertThat(containers.recorded().suspended()).containsExactly(Path.of("/wt/a"));
  }

  @Test
  void stopsTheTasksStacksWhenPlanProbeFailed() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt/a", TaskStatus.VERIFYING).build());
    when(verification.failures(any(), any())).thenReturn(List.of());
    when(verification.probed(eq("ABC-1"), any(), any()))
        .thenReturn(List.of(Probe.specified(Probe.Kind.REF, List.of("gone"), 0).probed(false, "")));

    job.runOn(state.tasks());

    assertThat(containers.recorded().suspended()).containsExactly(Path.of("/wt/a"));
  }

  @Test
  void stopsNoStacksOfTaskNobodyIsVerifying() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt/a", TaskStatus.IN_PROGRESS).build());

    job.runOn(state.tasks());

    assertThat(containers.recorded().suspended()).isEmpty();
  }
}
