package dev.jagt.orchestrator.eval;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public final class AcceptanceFixtureEnvironment implements AutoCloseable {

  private static final JsonMapper MAPPER = new JsonMapper();

  private final @Nullable HttpServer server;
  private final String url;
  private final Map<String, Reply> replies = new HashMap<>();
  private final List<HeardCall> requests = new CopyOnWriteArrayList<>();

  private AcceptanceFixtureEnvironment(String live) {
    server = null;
    url = live;
  }

  private AcceptanceFixtureEnvironment(Map<String, Object> environment) throws IOException {
    Yamls.mapOrEmpty(environment.get("login"))
        .forEach((role, said) ->
            replies.put(
                "GET /login/" + role,
                "ok".equals(said)
                    ? new Reply(200, "text/plain", "signed in as " + role)
                    : new Reply(401, "text/plain", String.valueOf(said))));
    Yamls.mapOrEmpty(environment.get("http"))
        .forEach((call, said) -> replies.put(call, http(Yamls.map(said))));
    Yamls.mapOrEmpty(environment.get("ui"))
        .forEach((page, said) ->
            replies.put("GET " + page, new Reply(200, "application/json", json(said))));
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/", this::answer);
    server.start();
    url = "http://127.0.0.1:" + server.getAddress().getPort();
  }

  public static AcceptanceFixtureEnvironment serve(Map<String, Object> environment) {
    if (environment.get("live") instanceof String live) {
      return new AcceptanceFixtureEnvironment(live);
    }
    try {
      return new AcceptanceFixtureEnvironment(environment);
    } catch (IOException unbound) {
      throw new UncheckedIOException("cannot bind a server for " + environment, unbound);
    }
  }

  public String url() {
    return url;
  }

  /** Every request the environment answered, in order, by method and path. */
  public List<HeardCall> requests() {
    return List.copyOf(requests);
  }

  @Override
  public void close() {
    if (server != null) {
      server.stop(0);
    }
  }

  private static Reply http(Map<String, Object> recorded) {
    int status = recorded.get("status") instanceof Number number ? number.intValue() : 200;
    String contentType =
        recorded.get("contentType") instanceof String type ? type : "application/json";
    Object body = recorded.get("body");
    if (body == null) {
      Map<String, Object> rest = new HashMap<>(recorded);
      rest.remove("status");
      rest.remove("contentType");
      return new Reply(status, contentType, rest.isEmpty() ? "" : json(rest));
    }
    return new Reply(status, contentType, body instanceof String text ? text : json(body));
  }

  private static String json(Object value) {
    try {
      return MAPPER.writeValueAsString(value);
    } catch (JacksonException unwritable) {
      throw new IllegalArgumentException("fixture not serialisable: " + value, unwritable);
    }
  }

  private void answer(HttpExchange exchange) throws IOException {
    requests.add(new HeardCall(exchange.getRequestMethod(), exchange.getRequestURI().getPath()));
    Reply reply =
        replies.getOrDefault(
            exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath(),
            new Reply(404, "text/plain", "no such page"));
    byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().set("Content-Type", reply.contentType());
    exchange.sendResponseHeaders(reply.status(), body.length == 0 ? -1 : body.length);
    if (body.length > 0) {
      exchange.getResponseBody().write(body);
    }
    exchange.close();
  }

  private record Reply(int status, String contentType, String body) {}
}
