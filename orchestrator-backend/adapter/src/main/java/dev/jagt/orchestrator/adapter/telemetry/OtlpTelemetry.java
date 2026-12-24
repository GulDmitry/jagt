package dev.jagt.orchestrator.adapter.telemetry;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.port.telemetry.Telemetry;
import dev.jagt.orchestrator.port.telemetry.TelemetryEvent;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Sends each event to an OTLP/HTTP collector as a JSON log export. The endpoint and the headers
 * come from the OpenTelemetry environment variables alone; the send is asynchronous, so a slow
 * collector never holds a task, and no header value is logged or shown.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "orchestrator.telemetry.kind", havingValue = "otlp")
class OtlpTelemetry implements Telemetry {

  static final String ENDPOINT = "OTEL_EXPORTER_OTLP_ENDPOINT";
  static final String HEADERS = "OTEL_EXPORTER_OTLP_HEADERS";

  private static final String DRIVER = "otlp";
  private static final String LOGS_PATH = "/v1/logs";
  private static final Duration TIMEOUT = Duration.ofSeconds(10);
  private static final int SUCCESS_CLASS = 2;

  private final HttpClient client;
  private final Reach reach;
  private final URI logs;
  private final Map<String, String> headers;

  OtlpTelemetry(HttpClient client, HostMachine host, Reach reach) {
    this.client = client;
    this.reach = reach;
    String endpoint =
        host.env(ENDPOINT)
            .filter(value -> !value.isBlank())
            .orElseThrow(() ->
                new IllegalStateException(
                    "orchestrator.telemetry.kind is otlp, and "
                        + ENDPOINT
                        + " is not set: set it to the collector's base URL, or set the kind to"
                        + " none."));
    logs =
        URI.create(
            endpoint.endsWith("/")
                ? endpoint.substring(0, endpoint.length() - 1) + LOGS_PATH
                : endpoint + LOGS_PATH);
    headers = headersOf(host.env(HEADERS).orElse(""));
  }

  @Override
  public void send(TelemetryEvent event) {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(logs)
            .timeout(TIMEOUT)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(OtlpLogBody.of(event)));
    headers.forEach(request::header);
    var _ =
        client
            .sendAsync(request.build(), HttpResponse.BodyHandlers.discarding())
            .whenComplete(this::settled);
  }

  private void settled(HttpResponse<Void> answer, Throwable failure) {
    if (failure == null && answer.statusCode() / 100 == SUCCESS_CLASS) {
      reach.reached(DRIVER, logs.getHost());
      return;
    }
    String cause = failure == null ? "status " + answer.statusCode() : failure.toString();
    reach.marked(
        new ReachLost(
                DRIVER,
                logs.getHost(),
                List.of(),
                "telemetry endpoint on " + logs.getHost() + " did not take an event")
            .withNeed(ReachNeed.OPTIONAL));
    log.atWarn()
        .setMessage("telemetry send failed")
        .addKeyValue("value", logs.getHost())
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "event dropped, the task goes on")
        .log();
  }

  private static Map<String, String> headersOf(String listed) {
    Map<String, String> parsed = new LinkedHashMap<>();
    for (String pair : listed.split(",", -1)) {
      int equals = pair.indexOf('=');
      if (equals > 0) {
        parsed.put(pair.substring(0, equals).strip(), pair.substring(equals + 1).strip());
      }
    }
    return parsed;
  }
}
