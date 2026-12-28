package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.job.telemetry.TelemetryProperties;
import dev.jagt.orchestrator.job.telemetry.TelemetryRelay;
import dev.jagt.orchestrator.service.FakeWorktreeContainers;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import lombok.With;

@With
public record TestVerifyJobBuilder(Path root) {

  public static TestVerifyJobBuilder verifyJob() {
    return new TestVerifyJobBuilder(Path.of("/state"));
  }

  public VerifyJob build(
      StateService state,
      Verification verification,
      AgentStatusReports statusReports,
      StepRelay relay) {
    return build(
        state,
        verification,
        statusReports,
        relay,
        Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC));
  }

  public VerifyJob build(
      StateService state,
      Verification verification,
      AgentStatusReports statusReports,
      StepRelay relay,
      Clock clock) {
    return new VerifyJob(
        state,
        verification,
        statusReports,
        new VerifyRounds(
            state,
            relay,
            statusReports,
            new TelemetryRelay(_ -> {}, new TelemetryProperties("none", List.of()), clock),
            clock),
        new TaskStacks(new FakeWorktreeContainers()));
  }
}
