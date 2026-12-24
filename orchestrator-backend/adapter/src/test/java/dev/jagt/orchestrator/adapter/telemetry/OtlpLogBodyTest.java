package dev.jagt.orchestrator.adapter.telemetry;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.telemetry.TelemetryEvent;
import dev.jagt.orchestrator.port.telemetry.TelemetryField;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class OtlpLogBodyTest {

  private final JsonMapper json = new JsonMapper();

  @Test
  void writesOneLogRecordNamedAndTimedByTheEvent() {
    TelemetryEvent event = new TelemetryEvent("task.state", 1_500L, Map.of());

    JsonNode record =
        json.readTree(OtlpLogBody.of(event)).at("/resourceLogs/0/scopeLogs/0/logRecords");

    assertThat(record).hasSize(1);
    assertThat(record.get(0).at("/body/stringValue").asString()).isEqualTo("task.state");
    assertThat(record.get(0).get("timeUnixNano").asString()).isEqualTo("1500000000");
    assertThat(record.get(0).get("attributes")).isEmpty();
  }

  @Test
  void writesEachFieldAsAnAttributeOfItsType() {
    TelemetryEvent event =
        new TelemetryEvent(
            "check.run",
            1_500L,
            Map.of(
                TelemetryField.CHECK,
                "build",
                TelemetryField.DURATION_MS,
                41_000L,
                TelemetryField.COST,
                0.25));

    JsonNode attributes =
        json.readTree(OtlpLogBody.of(event))
            .at("/resourceLogs/0/scopeLogs/0/logRecords/0/attributes");

    assertThat(attributes).hasSize(3);
    assertThat(attributes.get(0).get("key").asString()).isEqualTo("check");
    assertThat(attributes.get(0).at("/value/stringValue").asString()).isEqualTo("build");
    assertThat(attributes.get(1).get("key").asString()).isEqualTo("cost");
    assertThat(attributes.get(1).at("/value/doubleValue").asDouble()).isEqualTo(0.25);
    assertThat(attributes.get(2).get("key").asString()).isEqualTo("durationMs");
    assertThat(attributes.get(2).at("/value/intValue").asString()).isEqualTo("41000");
  }

  @Test
  void namesJagtAsTheService() {
    JsonNode resource =
        json.readTree(OtlpLogBody.of(new TelemetryEvent("task.state", 1L, Map.of())))
            .at("/resourceLogs/0/resource/attributes/0");

    assertThat(resource.get("key").asString()).isEqualTo("service.name");
    assertThat(resource.at("/value/stringValue").asString()).isEqualTo("jagt");
  }
}
