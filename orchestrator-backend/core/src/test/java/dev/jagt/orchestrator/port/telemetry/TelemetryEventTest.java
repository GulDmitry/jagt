package dev.jagt.orchestrator.port.telemetry;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TelemetryEventTest {

  @Test
  void holdsOnlyTheAllowListedFields() {
    TelemetryEvent event =
        TelemetryEvent.of(
            TelemetryEvent.STATE_CHANGED,
            7L,
            Set.of(TelemetryField.TASK_ID, TelemetryField.STATE),
            Map.of(
                TelemetryField.TASK_ID, "ABC-42",
                TelemetryField.STATE, "REVIEW_PENDING",
                TelemetryField.PROJECT, "shop"));

    assertThat(event.fields())
        .containsOnlyKeys(TelemetryField.TASK_ID, TelemetryField.STATE)
        .containsEntry(TelemetryField.STATE, "REVIEW_PENDING");
  }

  @Test
  void holdsNoFieldWhenNoneIsAllowListed() {
    TelemetryEvent event =
        TelemetryEvent.of(
            TelemetryEvent.CHECK_RAN, 7L, Set.of(), Map.of(TelemetryField.TASK_ID, "ABC-42"));

    assertThat(event.fields()).isEmpty();
    assertThat(event.name()).isEqualTo("check.run");
    assertThat(event.at()).isEqualTo(7L);
  }

  @Test
  void namesEveryFieldByItsConfigKey() {
    assertThat(TelemetryField.keys())
        .containsExactly(
            "taskId",
            "ticketKey",
            "project",
            "state",
            "check",
            "result",
            "durationMs",
            "tokens",
            "cost");
  }

  @Test
  void knowsNoFieldOutsideTheSet() {
    assertThat(TelemetryField.named("notes")).isEmpty();
    assertThat(TelemetryField.named("durationMs")).contains(TelemetryField.DURATION_MS);
  }
}
