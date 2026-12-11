package dev.jagt.orchestrator.surface.board.auth;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.service.session.SessionStreams;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@PasswordBoardTest
@MockitoBean(types = {UserNotifier.class, SessionStreams.class})
class PasswordLoginRefusalOnTomcatTest {

  @LocalServerPort private int port;

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "GET|/state|rebound.example.test|Accept: */*|403",
        "POST|/api/tasks/say|localhost|Origin: http://evil.example.test|403",
        "POST|/api/tasks/say|localhost|Accept: */*|403",
        "POST|/mcp|localhost|X-Working-Directory: /work/t|404",
        "POST|/api/agent/hooks|localhost|X-Working-Directory: /work/t|404",
        "POST|/mcp|localhost|X-Forwarded-For: 10.9.9.9|401",
        "POST|/api/agent/hooks|localhost|X-Forwarded-For: 10.9.9.9|401",
        "POST|/mcp;x=1|localhost|X-Working-Directory: /work/t|400",
        "POST|/api/agent/%2e%2e/tasks|localhost|X-Working-Directory: /work/t|400"
      })
  void answersItsRefusalNotTheLoginRedirect(
      String method, String path, String host, String header, int expected) throws Exception {
    String request =
        method
            + " "
            + path
            + " HTTP/1.1\r\nHost: "
            + host
            + ":"
            + port
            + "\r\n"
            + header
            + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";

    String status;
    try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
      socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
      status =
          new BufferedReader(
                  new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))
              .readLine();
    }

    assertThat(status).contains(" " + expected);
  }

  @Test
  void answersNotFoundNamingStaleRootTokenWhereClientRegistersWithoutOrigin() throws Exception {
    HttpResponse<String> response =
        HttpClient.newHttpClient()
            .send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/register"))
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build(),
                HttpResponse.BodyHandlers.ofString());

    assertThat(response.statusCode()).isEqualTo(404);
    assertThat(response.body())
        .isEqualTo(
            "jagt has no OAuth. A stale root token after a jagt restart sends a client here:"
                + " restart the session.");
  }

  @Test
  void everyResponseCarriesContentSecurityPolicyOfItsOwnOriginOnly() throws Exception {
    HttpResponse<String> response =
        HttpClient.newHttpClient()
            .send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login.html"))
                    .build(),
                HttpResponse.BodyHandlers.ofString());

    String policy = response.headers().firstValue("Content-Security-Policy").orElse("");
    assertThat(policy)
        .startsWith("default-src 'self'; script-src 'self' 'sha256-")
        .contains("object-src 'none'", "frame-ancestors 'none'")
        .doesNotContain("unsafe-eval", "http:", "https:", "*");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {"Origin: http://localhost:%d|401", "Accept: */*|403"})
  void refusesTheStreamOpenedWithoutLoginOrWithoutThePagesOrigin(String header, int status)
      throws Exception {
    String request =
        "GET /api/windows/stream?task=ABC-1 HTTP/1.1\r\nHost: localhost:"
            + port
            + "\r\n"
            + header.formatted(port)
            + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
            + "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Version: 13\r\n\r\n";

    String line;
    try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
      socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
      line =
          new BufferedReader(
                  new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))
              .readLine();
    }

    assertThat(line).contains(" " + status);
  }
}
