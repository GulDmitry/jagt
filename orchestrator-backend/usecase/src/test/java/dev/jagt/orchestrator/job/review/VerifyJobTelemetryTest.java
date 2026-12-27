package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.telemetry.TelemetryProperties;
import dev.jagt.orchestrator.job.telemetry.TelemetryRelay;
import dev.jagt.orchestrator.port.telemetry.TelemetryEvent;
import dev.jagt.orchestrator.port.telemetry.TelemetryField;
import dev.jagt.orchestrator.service.FakeWorktreeContainers;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VerifyJobTelemetryTest {

  @TempDir private Path root;

  private final FakeClock clock = new FakeClock();
  private final List<TelemetryEvent> sent = new ArrayList<>();
  private final Verification verification = mock(Verification.class);
  private StateService state;
  private VerifyJob job;

  @BeforeEach
  void jobOverTaskHoldingOneProbe() {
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
                    sent::add, new TelemetryProperties("otlp", List.of("check", "result")), clock),
                clock),
            new TaskStacks(new FakeWorktreeContainers()));
    Probe planned = Probe.specified(Probe.Kind.REF, List.of("main"), 0);
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .build()
            .withGate(g -> g.withProbes(List.of(planned))));
    when(verification.failures(any(), any())).thenReturn(List.of());
  }

  @Test
  void reportsPassingProbeRunAsPass() {
    when(verification.probed(any(), any(), any()))
        .thenReturn(
            List.of(Probe.specified(Probe.Kind.REF, List.of("main"), 0).probed(true, "exit 0")));

    job.runOn(state.tasks());

    assertThat(sent)
        .extracting(event -> event.fields().get(TelemetryField.RESULT))
        .containsExactly("pass");
  }

  @Test
  void reportsFailingProbeRunAsFail() {
    when(verification.probed(any(), any(), any()))
        .thenReturn(
            List.of(
                Probe.specified(Probe.Kind.ARTIFACT, List.of("docs/guide.md"), 0)
                    .probed(false, "no such file")));

    job.runOn(state.tasks());

    assertThat(sent)
        .extracting(event -> event.fields().get(TelemetryField.RESULT))
        .containsExactly("fail");
  }

  @Test
  void reportsNoProbeRunWhereTheTaskHoldsNoProbe() {
    state.updateTask("ABC-42", task -> task.withGate(g -> g.withProbes(List.of())));
    when(verification.probed(any(), any(), any())).thenReturn(List.of());

    job.runOn(state.tasks());

    assertThat(sent).isEmpty();
  }
}
