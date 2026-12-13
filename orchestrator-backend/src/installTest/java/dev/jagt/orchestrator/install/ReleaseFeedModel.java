package dev.jagt.orchestrator.install;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicReference;

final class ReleaseFeedModel {

  private final Path jar;
  private final AtomicReference<String> latest;
  private final Path work;
  private final boolean windows;
  private final HttpServer server;

  ReleaseFeedModel(Path jar, AtomicReference<String> latest, Path work, boolean windows)
      throws IOException {
    this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    this.jar = jar;
    this.latest = latest;
    this.work = work;
    this.windows = windows;
  }

  void start() throws IOException, InterruptedException, NoSuchAlgorithmException {
    String sum =
        HexFormat.of()
            .formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar)));
    server.createContext(
        "/latest",
        exchange -> {
          exchange.getResponseHeaders().add("Location", "/tag/v" + latest.get());
          exchange.sendResponseHeaders(302, -1);
          exchange.close();
        });
    HttpHandler sums =
        exchange -> {
          String name = exchange.getRequestURI().getPath().replaceAll(".*/", "");
          byte[] body =
              (sum + "  " + name.replace(".sha256", ".jar") + "\n")
                  .getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(200, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        };
    HttpHandler jarFile =
        exchange -> {
          byte[] body = Files.readAllBytes(jar);
          exchange.sendResponseHeaders(200, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        };
    server.createContext(
        "/download/",
        exchange -> {
          boolean checksum = exchange.getRequestURI().getPath().endsWith(".sha256");
          (checksum ? sums : jarFile).handle(exchange);
        });
    new RuntimeFeedModel(server, work, windows).serve();
    server.start();
  }

  String url() {
    return "http://127.0.0.1:" + server.getAddress().getPort();
  }

  void stop() {
    server.stop(0);
  }
}
