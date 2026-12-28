package dev.jagt.orchestrator.job.telemetry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.telemetry.TelemetryField;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class TelemetryPropertiesTest {

  @Test
  void sendsNothingAndListsNoFieldWhenNothingIsConfigured() {
    TelemetryProperties properties =
        new Binder(new MapConfigurationPropertySource(Map.of()))
            .bindOrCreate("orchestrator.telemetry", TelemetryProperties.class);

    assertThat(properties.kind()).isEqualTo("none");
    assertThat(properties.allowed()).isEmpty();
  }

  @Test
  void keepsTheKindTheConfigurationNames() {
    TelemetryProperties properties = new TelemetryProperties("webhook", List.of());

    assertThat(properties.kind()).isEqualTo("webhook");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "  "})
  void sendsNothingWhereTheKindIsBlank(String kind) {
    TelemetryProperties properties = new TelemetryProperties(kind, List.of());

    assertThat(properties.kind()).isEqualTo("none");
  }

  @Test
  void allowsTheListedFields() {
    TelemetryProperties properties =
        new Binder(
                new MapConfigurationPropertySource(
                    Map.of("orchestrator.telemetry.fields", "taskId,durationMs")))
            .bind("orchestrator.telemetry", TelemetryProperties.class)
            .get();

    assertThat(properties.allowed())
        .containsExactlyInAnyOrder(TelemetryField.TASK_ID, TelemetryField.DURATION_MS);
  }

  @Test
  @Tag("scenario:startup/a-field-outside-the-set")
  void refusesFieldOutsideTheSetNamingTheKey() {
    Binder binder =
        new Binder(
            new MapConfigurationPropertySource(
                Map.of("orchestrator.telemetry.fields", "taskId,notes")));

    assertThatThrownBy(() -> binder.bind("orchestrator.telemetry", TelemetryProperties.class))
        .isInstanceOf(BindException.class)
        .hasRootCauseInstanceOf(IllegalArgumentException.class)
        .rootCause()
        .hasMessageContaining("orchestrator.telemetry.fields")
        .hasMessageContaining("[notes]");
  }
}
