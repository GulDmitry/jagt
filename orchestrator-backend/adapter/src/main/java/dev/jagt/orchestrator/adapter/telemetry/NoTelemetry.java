package dev.jagt.orchestrator.adapter.telemetry;

import dev.jagt.orchestrator.port.telemetry.Telemetry;
import dev.jagt.orchestrator.port.telemetry.TelemetryEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    name = "orchestrator.telemetry.kind",
    havingValue = "none",
    matchIfMissing = true)
class NoTelemetry implements Telemetry {

  @Override
  public void send(TelemetryEvent event) {}
}
