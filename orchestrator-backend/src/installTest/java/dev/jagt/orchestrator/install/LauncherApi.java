package dev.jagt.orchestrator.install;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

final class LauncherApi {

  private final HttpClient http = HttpClient.newHttpClient();
  private final String api;

  LauncherApi(int port) {
    api = "http://127.0.0.1:" + port;
  }

  boolean answersState() throws IOException, InterruptedException {
    return http.send(get("/state"), HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
  }

  boolean offersUpgrade() throws IOException, InterruptedException {
    return http.send(get("/api/commands"), HttpResponse.BodyHandlers.ofString())
        .body()
        .contains("\"upgrade\"");
  }

  boolean startupCheckDone() throws IOException, InterruptedException {
    return http.send(get("/api/commands/jobs"), HttpResponse.BodyHandlers.ofString())
        .body()
        .lines()
        .anyMatch(line -> line.matches("^ +releasecheck .* ran .*"));
  }

  void runsTheReleaseCheck() throws IOException, InterruptedException {
    http.send(post("/api/commands/run?about=releasecheck"), HttpResponse.BodyHandlers.discarding());
  }

  void upgrades() throws IOException, InterruptedException {
    http.send(post("/api/commands/upgrade"), HttpResponse.BodyHandlers.discarding());
  }

  private HttpRequest get(String path) {
    return HttpRequest.newBuilder(URI.create(api + path)).build();
  }

  private HttpRequest post(String path) {
    return HttpRequest.newBuilder(URI.create(api + path))
        .header("Origin", api)
        .POST(HttpRequest.BodyPublishers.noBody())
        .build();
  }
}
