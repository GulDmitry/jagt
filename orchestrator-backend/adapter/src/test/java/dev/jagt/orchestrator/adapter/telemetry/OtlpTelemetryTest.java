package dev.jagt.orchestrator.adapter.telemetry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sun.net.httpserver.HttpServer;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.port.telemetry.TelemetryEvent;
import dev.jagt.orchestrator.port.telemetry.TelemetryField;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class OtlpTelemetryTest {

  private static final Duration WAIT_CEILING = Duration.ofMinutes(5);

  private final HostMachine host = mock(HostMachine.class);
  private final Reach reach = mock(Reach.class);
  private final List<String> paths = new CopyOnWriteArrayList<>();
  private final List<String> bodies = new CopyOnWriteArrayList<>();
  private final List<String> tokens = new CopyOnWriteArrayList<>();
  private final String loopback = InetAddress.getLoopbackAddress().getHostAddress();
  private HttpServer server;
  private int status = 200;

  @BeforeEach
  void collectorAnswering() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        exchange -> {
          paths.add(exchange.getRequestURI().getPath());
          tokens.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
          bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          exchange.sendResponseHeaders(status, -1);
          exchange.close();
        });
    server.start();
    when(host.env("OTEL_EXPORTER_OTLP_ENDPOINT"))
        .thenReturn(
            Optional.of("http://" + loopback + ":" + server.getAddress().getPort() + "/base/"));
    when(host.env("OTEL_EXPORTER_OTLP_HEADERS")).thenReturn(Optional.empty());
  }

  @AfterEach
  void collectorStopped() {
    server.stop(0);
  }

  @Test
  @org.junit.jupiter.api.Tag("scenario:startup/no-endpoint")
  void refusesToStartWhenNoEndpointVariableIsSet() {
    when(host.env("OTEL_EXPORTER_OTLP_ENDPOINT")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> new OtlpTelemetry(HttpClient.newHttpClient(), host, reach))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("OTEL_EXPORTER_OTLP_ENDPOINT");
  }

  @Test
  @org.junit.jupiter.api.Tag("scenario:startup/no-endpoint")
  void refusesToStartWhenTheEndpointVariableIsBlank() {
    when(host.env("OTEL_EXPORTER_OTLP_ENDPOINT")).thenReturn(Optional.of("  "));

    assertThatThrownBy(() -> new OtlpTelemetry(HttpClient.newHttpClient(), host, reach))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("OTEL_EXPORTER_OTLP_ENDPOINT");
  }

  @Test
  void postsTheEventToTheLogsPathOfTheEndpoint() {
    OtlpTelemetry telemetry = new OtlpTelemetry(HttpClient.newHttpClient(), host, reach);

    telemetry.send(
        new TelemetryEvent("task.state", 1_500L, Map.of(TelemetryField.TASK_ID, "ABC-42")));

    await().atMost(WAIT_CEILING).until(() -> !bodies.isEmpty());
    assertThat(paths).containsExactly("/base/v1/logs");
    assertThat(bodies.getFirst()).contains("task.state").contains("ABC-42");
  }

  @Test
  void sendsTheListedHeadersAndShowsNoneInReachMark() {
    when(host.env("OTEL_EXPORTER_OTLP_HEADERS"))
        .thenReturn(Optional.of("Authorization=Bearer abc"));
    status = 500;
    OtlpTelemetry telemetry = new OtlpTelemetry(HttpClient.newHttpClient(), host, reach);

    telemetry.send(new TelemetryEvent("task.state", 1L, Map.of()));

    await().atMost(WAIT_CEILING).until(() -> !tokens.isEmpty());
    assertThat(tokens).containsExactly("Bearer abc");
    ArgumentCaptor<ReachLost> lost = ArgumentCaptor.forClass(ReachLost.class);
    await().atMost(WAIT_CEILING).untilAsserted(() -> verify(reach).marked(lost.capture()));
    assertThat(lost.getValue().host()).isEqualTo(loopback);
    assertThat(lost.getValue().scope().need()).isEqualTo(ReachNeed.OPTIONAL);
    assertThat(lost.getValue().said()).doesNotContain("abc");
  }

  @Test
  void ignoresListedHeaderWithNoName() {
    when(host.env("OTEL_EXPORTER_OTLP_HEADERS"))
        .thenReturn(Optional.of("=orphan,Authorization=Bearer abc"));
    OtlpTelemetry telemetry = new OtlpTelemetry(HttpClient.newHttpClient(), host, reach);

    telemetry.send(new TelemetryEvent("task.state", 1L, Map.of()));

    await().atMost(WAIT_CEILING).until(() -> !tokens.isEmpty());
    assertThat(tokens).containsExactly("Bearer abc");
  }

  @Test
  void endsTheReachMarkWhenTheNextSendSucceeds() {
    OtlpTelemetry telemetry = new OtlpTelemetry(HttpClient.newHttpClient(), host, reach);

    telemetry.send(new TelemetryEvent("task.state", 1L, Map.of()));

    await()
        .atMost(WAIT_CEILING)
        .untilAsserted(() -> verify(reach).reached(eq("otlp"), eq(loopback)));
  }

  @Test
  @org.junit.jupiter.api.Tag("scenario:startup/an-unreachable-endpoint")
  void marksTheEndpointLostWhenNothingListens() {
    server.stop(0);
    OtlpTelemetry telemetry = new OtlpTelemetry(HttpClient.newHttpClient(), host, reach);

    telemetry.send(new TelemetryEvent("task.state", 1L, Map.of()));

    await().atMost(WAIT_CEILING).untilAsserted(() -> verify(reach).marked(any(ReachLost.class)));
  }
}
