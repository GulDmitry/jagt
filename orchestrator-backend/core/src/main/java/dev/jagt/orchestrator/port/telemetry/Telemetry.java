package dev.jagt.orchestrator.port.telemetry;

/**
 * Where jagt reports what its tasks do; one driver per vendor, chosen in {@code jagt.yml}. A send
 * never blocks the caller and never fails it: a driver that cannot reach its endpoint says so
 * through jagt's reach.
 */
@FunctionalInterface
public interface Telemetry {

  void send(TelemetryEvent event);
}
