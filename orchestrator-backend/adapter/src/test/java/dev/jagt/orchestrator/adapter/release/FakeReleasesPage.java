package dev.jagt.orchestrator.adapter.release;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

/** A releases page on a loopback port, in the shape GitHub serves: {@code latest} redirects. */
final class FakeReleasesPage implements HttpHandler, AutoCloseable {

  private static final int OK = 200;
  private static final int FOUND = 302;
  private static final int NOT_FOUND = 404;

  private final Optional<String> latest;
  private final Map<String, String> assets;
  private final HttpServer server;

  private FakeReleasesPage(Optional<String> latest, Map<String, String> assets) {
    this.latest = latest;
    this.assets = assets;
    try {
      server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    } catch (IOException e) {
      throw new UncheckedIOException("no loopback port for the page of " + latest, e);
    }
    server.createContext("/", this);
    server.start();
  }

  static FakeReleasesPage publishing(String version, String jar, String sums) {
    String folder = "/releases/download/v" + version + "/jagt-" + version;
    return new FakeReleasesPage(
        Optional.of(version), Map.of(folder + ".jar", jar, folder + ".sha256", sums));
  }

  static FakeReleasesPage empty() {
    return new FakeReleasesPage(Optional.empty(), Map.of());
  }

  static FakeReleasesPage gone() {
    FakeReleasesPage page = empty();
    page.close();
    return page;
  }

  String url() {
    return "http://127.0.0.1:" + server.getAddress().getPort() + "/releases";
  }

  @Override
  public void close() {
    server.stop(0);
  }

  @Override
  public void handle(HttpExchange exchange) throws IOException {
    String path = exchange.getRequestURI().getPath();
    if (latest.isPresent() && "/releases/latest".equals(path)) {
      exchange.getResponseHeaders().add("Location", "/releases/tag/v" + latest.get());
      exchange.sendResponseHeaders(FOUND, -1);
    } else if (assets.containsKey(path)) {
      byte[] body = assets.get(path).getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(OK, body.length);
      exchange.getResponseBody().write(body);
    } else {
      exchange.sendResponseHeaders(NOT_FOUND, -1);
    }
    exchange.close();
  }
}
