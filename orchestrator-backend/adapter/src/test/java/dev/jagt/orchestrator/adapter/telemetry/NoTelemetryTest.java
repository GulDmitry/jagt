package dev.jagt.orchestrator.adapter.telemetry;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.telemetry.Telemetry;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class NoTelemetryTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner().withUserConfiguration(NoTelemetry.class);

  @Test
  @Tag("scenario:startup/telemetry-unset")
  void isChosenWhenNoKindIsSet() {
    runner.run(context -> assertThat(context).hasSingleBean(NoTelemetry.class));
  }

  @Test
  void isChosenWhenKindIsNone() {
    runner
        .withPropertyValues("orchestrator.telemetry.kind=none")
        .run(context ->
            assertThat(context.getBean(Telemetry.class)).isInstanceOf(NoTelemetry.class));
  }

  @Test
  void isNotChosenWhenAnotherKindIsSet() {
    runner
        .withPropertyValues("orchestrator.telemetry.kind=otlp")
        .run(context -> assertThat(context).doesNotHaveBean(Telemetry.class));
  }
}
