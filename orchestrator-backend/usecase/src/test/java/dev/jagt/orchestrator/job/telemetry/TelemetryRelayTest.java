package dev.jagt.orchestrator.job.telemetry;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.port.telemetry.Telemetry;
import dev.jagt.orchestrator.port.telemetry.TelemetryEvent;
import dev.jagt.orchestrator.port.telemetry.TelemetryField;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TelemetryRelayTest {

  private final FakeClock clock = new FakeClock();
  private final List<TelemetryEvent> sent = new ArrayList<>();
  private final Telemetry telemetry = sent::add;
  private final TaskState inProgress =
      TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS)
          .ticket(ticket -> ticket.alias("ABC-42"))
          .build();
  private final TaskState reviewPending =
      TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING)
          .ticket(ticket -> ticket.alias("ABC-42"))
          .build();

  @Test
  @Tag("scenario:startup/a-state-change")
  void sendsOneEventWithOnlyTheListedFieldsWhenTaskMovesOn() {
    TelemetryRelay relay =
        new TelemetryRelay(
            telemetry, new TelemetryProperties("otlp", List.of("taskId", "state")), clock);

    relay.stateWritten(
        new StateWritten(Map.of("ABC-42", inProgress), Map.of("ABC-42", reviewPending)));

    assertThat(sent).hasSize(1);
    assertThat(sent.getFirst().name()).isEqualTo("task.state");
    assertThat(sent.getFirst().at()).isEqualTo(1_792_749_600_000L);
    assertThat(sent.getFirst().fields())
        .containsOnlyKeys(TelemetryField.TASK_ID, TelemetryField.STATE)
        .containsEntry(TelemetryField.TASK_ID, "ABC-42")
        .containsEntry(TelemetryField.STATE, "REVIEW_PENDING");
  }

  @Test
  void sendsOneEventPerTaskThatMovedAndNoneForTaskThatStayed() {
    TelemetryRelay relay =
        new TelemetryRelay(telemetry, new TelemetryProperties("otlp", List.of("taskId")), clock);

    relay.stateWritten(
        new StateWritten(
            Map.of("ABC-42", inProgress, "ABC-43", inProgress),
            Map.of("ABC-42", reviewPending, "ABC-43", inProgress)));

    assertThat(sent).hasSize(1);
    assertThat(sent.getFirst().fields()).containsEntry(TelemetryField.TASK_ID, "ABC-42");
  }

  @Test
  void sendsEventForNewTask() {
    TelemetryRelay relay =
        new TelemetryRelay(telemetry, new TelemetryProperties("otlp", List.of("state")), clock);

    relay.stateWritten(new StateWritten(Map.of(), Map.of("ABC-42", inProgress)));

    assertThat(sent).hasSize(1);
    assertThat(sent.getFirst().fields()).containsEntry(TelemetryField.STATE, "IN_PROGRESS");
  }

  @Test
  @Tag("scenario:startup/fields-unset")
  void carriesNameAndTimeAloneWhenNoFieldIsListed() {
    TelemetryRelay relay =
        new TelemetryRelay(telemetry, new TelemetryProperties("none", List.of()), clock);

    relay.stateWritten(
        new StateWritten(Map.of("ABC-42", inProgress), Map.of("ABC-42", reviewPending)));

    assertThat(sent).hasSize(1);
    assertThat(sent.getFirst().fields()).isEmpty();
  }

  @Test
  @Tag("scenario:startup/a-check-run")
  void sendsOneEventWithTheCheckFactsWhenCheckRuns() {
    TelemetryRelay relay =
        new TelemetryRelay(
            telemetry,
            new TelemetryProperties("otlp", List.of("check", "result", "durationMs")),
            clock);

    relay.checkFailed("ABC-42", inProgress, "build", Duration.ofSeconds(41));

    assertThat(sent).hasSize(1);
    assertThat(sent.getFirst().name()).isEqualTo("check.run");
    assertThat(sent.getFirst().fields())
        .containsOnlyKeys(TelemetryField.CHECK, TelemetryField.RESULT, TelemetryField.DURATION_MS)
        .containsEntry(TelemetryField.CHECK, "build")
        .containsEntry(TelemetryField.RESULT, "fail")
        .containsEntry(TelemetryField.DURATION_MS, 41_000L);
  }

  @Test
  void reportsPassedCheckAsPass() {
    TelemetryRelay relay =
        new TelemetryRelay(telemetry, new TelemetryProperties("otlp", List.of("result")), clock);

    relay.checkPassed("ABC-42", inProgress, "build", Duration.ofSeconds(1));

    assertThat(sent.getFirst().fields()).containsEntry(TelemetryField.RESULT, "pass");
  }

  @Test
  void carriesTicketKeyAndProjectOfTheTask() {
    TelemetryRelay relay =
        new TelemetryRelay(
            telemetry, new TelemetryProperties("otlp", List.of("ticketKey", "project")), clock);

    relay.checkPassed("ABC-42", inProgress, "build", Duration.ofSeconds(1));

    assertThat(sent.getFirst().fields())
        .containsEntry(TelemetryField.TICKET_KEY, "ABC-42")
        .containsEntry(TelemetryField.PROJECT, "shop");
  }
}
