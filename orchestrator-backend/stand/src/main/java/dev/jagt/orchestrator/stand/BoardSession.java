package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

final class BoardSession {

  static final Duration READING = Duration.ofSeconds(60);

  private final HttpClient http =
      HttpClient.newBuilder()
          .cookieHandler(new CookieManager())
          .connectTimeout(Duration.ofSeconds(30))
          .build();
  private final HttpClient bare =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();
  private final ObjectMapper mapper = JsonMapper.builder().build();
  private final String base;
  private final String password;
  private boolean loggedIn;

  BoardSession(String base, String password) {
    this.base = base;
    this.password = password;
  }

  String base() {
    return base;
  }

  JsonNode post(String path, String body, Duration timeout) {
    return mapper.readTree(postText(path, body, timeout));
  }

  String postText(String path, String body, Duration timeout) {
    HttpResponse<String> response =
        send(
            HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json")
                .header("Origin", base)
                .timeout(timeout)
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    if (response.statusCode() != HttpURLConnection.HTTP_OK) {
      throw new StandFailure(path + " answered " + response.statusCode() + ": " + response.body());
    }
    return response.body();
  }

  JsonNode get(String path) {
    return mapper.readTree(
        send(HttpRequest.newBuilder(URI.create(base + path)).timeout(READING).GET()).body());
  }

  HttpResponse<String> send(HttpRequest.Builder request) {
    login();
    HttpResponse<String> response = transmit(request);
    boolean unauthenticated = response.statusCode() == 401 || response.statusCode() / 100 == 3;
    if (unauthenticated && !password.isEmpty()) {
      forget();
      login();
      return transmit(request);
    }
    return response;
  }

  HttpResponse<String> anonymously(HttpRequest.Builder request) {
    return through(request, bare);
  }

  private synchronized void forget() {
    loggedIn = false;
  }

  private synchronized void login() {
    if (password.isEmpty() || loggedIn) {
      return;
    }
    HttpResponse<String> response =
        transmit(
            HttpRequest.newBuilder(URI.create(base + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Origin", base)
                .timeout(READING)
                .POST(
                    HttpRequest.BodyPublishers.ofString(
                        "username=owner&password="
                            + URLEncoder.encode(password, StandardCharsets.UTF_8))));
    if (response.statusCode() >= HttpURLConnection.HTTP_BAD_REQUEST) {
      throw new StandFailure("login at " + base + " answered " + response.statusCode());
    }
    loggedIn = true;
  }

  private HttpResponse<String> transmit(HttpRequest.Builder request) {
    return through(request, http);
  }

  private HttpResponse<String> through(HttpRequest.Builder request, HttpClient client) {
    try {
      return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    } catch (IOException e) {
      throw new StandFailure("jagt at " + base + " did not answer", e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new StandFailure("interrupted waiting for jagt at " + base, e);
    }
  }
}
