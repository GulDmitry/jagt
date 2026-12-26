package dev.jagt.orchestrator.surface.board.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.session.SessionStreams;
import dev.jagt.orchestrator.task.observe.Reading;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

@PasswordLoginBoardTest
class PasswordLoginOnTomcatTest {

  @LocalServerPort private int port;

  private final SessionStreams streams;

  @Autowired
  PasswordLoginOnTomcatTest(SessionStreams streams) {
    this.streams = streams;
  }

  @Test
  void nextRequestLandsOnLoginPageAfterLogout() throws Exception {
    String base = "http://localhost:" + port;
    try (HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build()) {
      client.send(
          HttpRequest.newBuilder(URI.create(base + "/login"))
              .header("Origin", base)
              .header("Content-Type", "application/x-www-form-urlencoded")
              .POST(HttpRequest.BodyPublishers.ofString("username=owner&password=secret"))
              .build(),
          HttpResponse.BodyHandlers.discarding());
      int signedIn =
          client
              .send(
                  HttpRequest.newBuilder(URI.create(base + "/state")).build(),
                  HttpResponse.BodyHandlers.discarding())
              .statusCode();

      client.send(
          HttpRequest.newBuilder(URI.create(base + "/logout"))
              .header("Origin", base)
              .POST(HttpRequest.BodyPublishers.noBody())
              .build(),
          HttpResponse.BodyHandlers.discarding());
      HttpResponse<Void> afterwards =
          client.send(
              HttpRequest.newBuilder(URI.create(base + "/state")).build(),
              HttpResponse.BodyHandlers.discarding());

      assertThat(signedIn).isEqualTo(404);
      assertThat(afterwards.statusCode()).isEqualTo(302);
      assertThat(afterwards.headers().firstValue("Location").orElse("")).endsWith("/login.html");
    }
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "POST|/api/interactions|*/*|/",
        "GET|/api/tasks|*/*|/",
        "GET|/state|application/json|/",
        "GET|/state|*/*|/",
        "GET|/favicon.ico|image/avif,image/webp,*/*;q=0.8|/",
        "GET|/state|text/html,*/*;q=0.8|/state?continue"
      })
  void loginReturnsOnlyToPageTheLoggedOutBrowserAsked(
      String method, String path, String accept, String landing) throws Exception {
    String base = "http://localhost:" + port;
    try (HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build()) {
      client.send(
          HttpRequest.newBuilder(URI.create(base + path))
              .header("Origin", base)
              .header("Accept", accept)
              .header("Content-Type", "application/json")
              .method(method, HttpRequest.BodyPublishers.noBody())
              .build(),
          HttpResponse.BodyHandlers.discarding());

      HttpResponse<Void> login =
          client.send(
              HttpRequest.newBuilder(URI.create(base + "/login"))
                  .header("Origin", base)
                  .header(
                      "X-Forwarded-For",
                      InetAddress.getByAddress(new byte[] {10, 9, 9, 7}).getHostAddress())
                  .header("Content-Type", "application/x-www-form-urlencoded")
                  .POST(HttpRequest.BodyPublishers.ofString("username=owner&password=secret"))
                  .build(),
              HttpResponse.BodyHandlers.discarding());

      assertThat(login.headers().firstValue("Location")).contains(base + landing);
    }
  }

  @Test
  void refusesPeerThatFailedThePasswordTwiceEvenWithTheRightOne() throws Exception {
    String base = "http://localhost:" + port;
    try (HttpClient client = HttpClient.newHttpClient()) {
      HttpRequest.Builder wrong =
          HttpRequest.newBuilder(URI.create(base + "/login"))
              .header("Origin", base)
              .header(
                  "X-Forwarded-For",
                  InetAddress.getByAddress(new byte[] {10, 9, 9, 1}).getHostAddress())
              .header("Content-Type", "application/x-www-form-urlencoded");
      client.send(
          wrong.POST(HttpRequest.BodyPublishers.ofString("username=owner&password=nope")).build(),
          HttpResponse.BodyHandlers.discarding());
      client.send(
          wrong.POST(HttpRequest.BodyPublishers.ofString("username=owner&password=nope")).build(),
          HttpResponse.BodyHandlers.discarding());

      HttpResponse<Void> third =
          client.send(
              wrong
                  .POST(HttpRequest.BodyPublishers.ofString("username=owner&password=secret"))
                  .build(),
              HttpResponse.BodyHandlers.discarding());

      assertThat(third.statusCode()).isEqualTo(429);
      assertThat(third.headers().firstValue("Retry-After")).contains("301");
    }
  }

  @Test
  void backsOffOnlyTheForwardedClientBehindOneIngress() throws Exception {
    String base = "http://localhost:" + port;
    try (HttpClient client = HttpClient.newHttpClient()) {
      HttpRequest.Builder attacker =
          HttpRequest.newBuilder(URI.create(base + "/login"))
              .header("Origin", base)
              .header(
                  "X-Forwarded-For",
                  InetAddress.getByAddress(new byte[] {10, 9, 9, 5}).getHostAddress())
              .header("Content-Type", "application/x-www-form-urlencoded");
      for (int i = 0; i < 2; i++) {
        client.send(
            attacker
                .POST(HttpRequest.BodyPublishers.ofString("username=owner&password=nope"))
                .build(),
            HttpResponse.BodyHandlers.discarding());
      }

      HttpResponse<Void> other =
          client.send(
              HttpRequest.newBuilder(URI.create(base + "/login"))
                  .header("Origin", base)
                  .header(
                      "X-Forwarded-For",
                      InetAddress.getByAddress(new byte[] {10, 9, 9, 6}).getHostAddress())
                  .header("Content-Type", "application/x-www-form-urlencoded")
                  .POST(HttpRequest.BodyPublishers.ofString("username=owner&password=secret"))
                  .build(),
              HttpResponse.BodyHandlers.discarding());

      assertThat(other.statusCode()).isEqualTo(302);
    }
  }

  @Test
  void sendsWrongPasswordBackToTheLoginPageWithTheError() throws Exception {
    String base = "http://localhost:" + port;

    HttpResponse<Void> response =
        HttpClient.newHttpClient()
            .send(
                HttpRequest.newBuilder(URI.create(base + "/login"))
                    .header("Origin", base)
                    .header(
                        "X-Forwarded-For",
                        InetAddress.getByAddress(new byte[] {10, 9, 9, 2}).getHostAddress())
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("username=owner&password=nope"))
                    .build(),
                HttpResponse.BodyHandlers.discarding());

    assertThat(response.statusCode()).isEqualTo(302);
    assertThat(response.headers().firstValue("Location").orElse("")).endsWith("/login.html?error");
  }

  @Test
  void sendsRightPasswordToTheBoard() throws Exception {
    String base = "http://localhost:" + port;

    HttpResponse<Void> response =
        HttpClient.newHttpClient()
            .send(
                HttpRequest.newBuilder(URI.create(base + "/login"))
                    .header("Origin", base)
                    .header(
                        "X-Forwarded-For",
                        InetAddress.getByAddress(new byte[] {10, 9, 9, 3}).getHostAddress())
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("username=owner&password=secret"))
                    .build(),
                HttpResponse.BodyHandlers.discarding());

    assertThat(response.statusCode()).isEqualTo(302);
    assertThat(response.headers().firstValue("Location").orElse("")).endsWith("/");
  }

  @Test
  void forgetsPeersFailureWhenItLogsInBeforeTheLimit() throws Exception {
    String base = "http://localhost:" + port;
    try (HttpClient client = HttpClient.newHttpClient()) {
      HttpRequest.Builder login =
          HttpRequest.newBuilder(URI.create(base + "/login"))
              .header("Origin", base)
              .header(
                  "X-Forwarded-For",
                  InetAddress.getByAddress(new byte[] {10, 9, 9, 4}).getHostAddress())
              .header("Content-Type", "application/x-www-form-urlencoded");
      client.send(
          login.POST(HttpRequest.BodyPublishers.ofString("username=owner&password=nope")).build(),
          HttpResponse.BodyHandlers.discarding());
      client.send(
          login.POST(HttpRequest.BodyPublishers.ofString("username=owner&password=secret")).build(),
          HttpResponse.BodyHandlers.discarding());
      client.send(
          login.POST(HttpRequest.BodyPublishers.ofString("username=owner&password=nope")).build(),
          HttpResponse.BodyHandlers.discarding());

      HttpResponse<Void> next =
          client.send(
              login
                  .POST(HttpRequest.BodyPublishers.ofString("username=owner&password=secret"))
                  .build(),
              HttpResponse.BodyHandlers.discarding());

      assertThat(next.statusCode()).isEqualTo(302);
    }
  }

  @Test
  void letsSignedInHumanOpenTheStreamAndClosesItWhereNoWindowHoldsTheSession() throws Exception {
    when(streams.ofTask(eq("ABC-1"), anyInt(), anyInt(), any())).thenReturn(new Reading.Gone<>());
    String base = "http://localhost:" + port;
    CookieManager cookies = new CookieManager();
    try (HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build()) {
      client.send(
          HttpRequest.newBuilder(URI.create(base + "/login"))
              .header("Origin", base)
              .header("Content-Type", "application/x-www-form-urlencoded")
              .POST(HttpRequest.BodyPublishers.ofString("username=owner&password=secret"))
              .build(),
          HttpResponse.BodyHandlers.discarding());
      String session =
          cookies.getCookieStore().getCookies().stream()
              .map(HttpCookie::toString)
              .collect(Collectors.joining("; "));
      AtomicInteger closedWith = new AtomicInteger();
      CountDownLatch closed = new CountDownLatch(1);

      client
          .newWebSocketBuilder()
          .header("Origin", base)
          .header("Cookie", session)
          .buildAsync(
              URI.create("ws://localhost:" + port + "/api/windows/stream?task=ABC-1"),
              new WebSocket.Listener() {
                @Override
                public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
                  closedWith.set(code);
                  closed.countDown();
                  return CompletableFuture.completedFuture(null);
                }
              })
          .join();

      closed.await();

      assertThat(closedWith).hasValue(4404);
    }
  }
}
