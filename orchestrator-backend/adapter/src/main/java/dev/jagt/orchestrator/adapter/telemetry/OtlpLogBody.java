package dev.jagt.orchestrator.adapter.telemetry;

import dev.jagt.orchestrator.port.telemetry.TelemetryEvent;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/** One event as the OTLP/HTTP JSON body of a log export: a resource, a scope, one log record. */
final class OtlpLogBody {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final long NANOS_PER_MILLI = 1_000_000L;
  private static final int INFO = 9;

  private OtlpLogBody() {}

  static String of(TelemetryEvent event) {
    Map<String, Object> record = new LinkedHashMap<>();
    record.put("timeUnixNano", Long.toString(event.at() * NANOS_PER_MILLI));
    record.put("severityNumber", INFO);
    record.put("severityText", "INFO");
    record.put("body", Map.of("stringValue", event.name()));
    record.put("attributes", attributes(event));
    Map<String, Object> scope =
        Map.of("scope", Map.of("name", "jagt"), "logRecords", List.of(record));
    Map<String, Object> resource = Map.of("attributes", List.of(attribute("service.name", "jagt")));
    return JSON.writeValueAsString(
        Map.of("resourceLogs", List.of(Map.of("resource", resource, "scopeLogs", List.of(scope)))));
  }

  private static List<Map<String, Object>> attributes(TelemetryEvent event) {
    return event.fields().entrySet().stream()
        .sorted(Comparator.comparing(entry -> entry.getKey().key()))
        .map(entry -> attribute(entry.getKey().key(), entry.getValue()))
        .toList();
  }

  private static Map<String, Object> attribute(String key, Object value) {
    return Map.of("key", key, "value", typed(value));
  }

  private static Map<String, Object> typed(Object value) {
    if (value instanceof Long whole) {
      return Map.of("intValue", Long.toString(whole));
    }
    if (value instanceof Double fraction) {
      return Map.of("doubleValue", fraction);
    }
    return Map.of("stringValue", value.toString());
  }
}
