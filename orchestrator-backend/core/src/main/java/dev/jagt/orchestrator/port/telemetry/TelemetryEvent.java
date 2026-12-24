package dev.jagt.orchestrator.port.telemetry;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * One event: its name, its time and the allow-listed fields it has. The constructor is the one
 * gate: a field outside {@code allowed} is never held, so no driver filters again.
 */
public record TelemetryEvent(String name, long at, Map<TelemetryField, Object> fields) {

  public static final String STATE_CHANGED = "task.state";
  public static final String CHECK_RAN = "check.run";

  public TelemetryEvent {
    fields = Map.copyOf(fields);
  }

  public static TelemetryEvent of(
      String name, long at, Set<TelemetryField> allowed, Map<TelemetryField, Object> offered) {
    Map<TelemetryField, Object> kept = new EnumMap<>(TelemetryField.class);
    offered.forEach((field, value) -> {
      if (allowed.contains(field)) {
        kept.put(field, value);
      }
    });
    return new TelemetryEvent(name, at, kept);
  }
}
