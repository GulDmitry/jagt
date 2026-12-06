package dev.jagt.orchestrator.stand;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class GhRoute implements HttpHandler {

  private final FakeGh gh;

  GhRoute(FakeGh gh) {
    this.gh = gh;
  }

  @Override
  public void handle(HttpExchange exchange) throws IOException {
    try (exchange) {
      String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      List<String> args = new ArrayList<>(List.of(body.split("\0", -1)));
      args.removeLast();
      int status = 200;
      String printed;
      try {
        printed = gh.run(args);
      } catch (StandFailure refused) {
        status = 400;
        printed = Objects.requireNonNullElse(refused.getMessage(), "refused");
      }
      byte[] bytes = printed.getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(status, bytes.length);
      exchange.getResponseBody().write(bytes);
    }
  }
}
