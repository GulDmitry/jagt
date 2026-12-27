package dev.jagt.orchestrator.adapter.instance;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * The board of a copy as far as its launcher can tell: it answers {@code /state} and {@code /args}.
 * {@link #jar} packs it into a jar {@code java -jar} runs.
 */
public final class FakeBoard implements HttpHandler {

  private static final long ORPHAN_PARENT = 1;

  private final String body;

  private FakeBoard(String body) {
    this.body = body;
  }

  public static void main(String[] args) throws IOException, InterruptedException {
    int port =
        Arrays.stream(args)
            .filter(arg -> arg.startsWith("--server.port="))
            .map(arg -> Integer.parseInt(arg.substring("--server.port=".length())))
            .findFirst()
            .orElseThrow();
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
    server.createContext("/state", new FakeBoard("{}"));
    server.createContext("/args", new FakeBoard(String.join("\n", args)));
    server.start();
    ProcessHandle parent = ProcessHandle.current().parent().orElseThrow();
    if (parent.pid() != ORPHAN_PARENT) {
      parent.onExit().join();
    }
    server.stop(0);
  }

  public static Path jar(Path file) throws IOException {
    Manifest manifest = new Manifest();
    manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
    manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, FakeBoard.class.getName());
    String entry = FakeBoard.class.getName().replace('.', '/') + ".class";
    try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(file), manifest);
        InputStream bytes = FakeBoard.class.getResourceAsStream("FakeBoard.class")) {
      jar.putNextEntry(new JarEntry(entry));
      jar.write(bytes.readAllBytes());
      jar.closeEntry();
    }
    return file;
  }

  @Override
  public void handle(HttpExchange exchange) throws IOException {
    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
    exchange.sendResponseHeaders(200, bytes.length);
    exchange.getResponseBody().write(bytes);
    exchange.close();
  }
}
