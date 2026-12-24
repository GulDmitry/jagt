package dev.jagt.orchestrator.job.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.job.telemetry.TelemetryProperties;
import dev.jagt.orchestrator.job.telemetry.TelemetryRelay;
import dev.jagt.orchestrator.port.telemetry.TelemetryEvent;
import dev.jagt.orchestrator.port.telemetry.TelemetryField;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class VerifyRoundsTelemetryTest {

  private final FakeClock clock = new FakeClock();
  private final List<TelemetryEvent> sent = new ArrayList<>();
  private final VerifyRounds rounds =
      new VerifyRounds(
          mock(StateService.class),
          mock(StepRelay.class),
          mock(AgentStatusReports.class),
          new TelemetryRelay(
              sent::add,
              new TelemetryProperties("otlp", List.of("check", "result", "durationMs")),
              clock),
          clock);
  private final TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.VERIFYING).build();

  @Test
  void reportsFailedRunWithItsDuration() {
    List<String> failures =
        rounds.timed(
            "ABC-42",
            task,
            "verify",
            true,
            () -> {
              clock.advance(Duration.ofSeconds(41));
              return List.of("[shop] `build` exited 1");
            },
            List::isEmpty);

    assertThat(failures).hasSize(1);
    assertThat(sent).hasSize(1);
    assertThat(sent.getFirst().fields())
        .containsOnlyKeys(TelemetryField.CHECK, TelemetryField.RESULT, TelemetryField.DURATION_MS)
        .containsEntry(TelemetryField.CHECK, "verify")
        .containsEntry(TelemetryField.RESULT, "fail")
        .containsEntry(TelemetryField.DURATION_MS, 41_000L);
  }

  @Test
  void reportsPassingRunAsPass() {
    rounds.timed("ABC-42", task, "verify", true, List::<String>of, List::isEmpty);

    assertThat(sent.getFirst().fields()).containsEntry(TelemetryField.RESULT, "pass");
  }

  @Test
  void reportsNothingWhenNoCommandRan() {
    rounds.timed("ABC-42", task, "verify", false, List::<String>of, List::isEmpty);

    assertThat(sent).isEmpty();
  }
}
