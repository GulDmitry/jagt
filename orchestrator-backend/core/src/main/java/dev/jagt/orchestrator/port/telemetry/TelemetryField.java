package dev.jagt.orchestrator.port.telemetry;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** The closed set of facts an event may hold; none of them is free text. */
public enum TelemetryField {
  TASK_ID("taskId"),
  TICKET_KEY("ticketKey"),
  PROJECT("project"),
  STATE("state"),
  CHECK("check"),
  RESULT("result"),
  DURATION_MS("durationMs"),
  TOKENS("tokens"),
  COST("cost");

  private final String key;

  TelemetryField(String key) {
    this.key = key;
  }

  /** The name {@code orchestrator.telemetry.fields} and the wire use. */
  public String key() {
    return key;
  }

  public static Optional<TelemetryField> named(String key) {
    return Arrays.stream(values()).filter(field -> field.key.equals(key)).findFirst();
  }

  public static List<String> keys() {
    return Arrays.stream(values()).map(TelemetryField::key).toList();
  }
}
