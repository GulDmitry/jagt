package dev.jagt.orchestrator.adapter.release;

import static dev.jagt.orchestrator.adapter.release.TestGithubReleaseFeedBuilder.githubReleaseFeed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import dev.jagt.orchestrator.config.declared.ReleaseFeedProperties;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GithubReleaseFeedTest {

  @Test
  void namesItsDriverAndTheHostOfItsUrl() {
    GithubReleaseFeed feed =
        githubReleaseFeed().withUrl("https://git.example.invalid/org/app/releases/").build();

    assertThat(feed.driver()).isEqualTo("github");
    assertThat(feed.host()).isEqualTo("git.example.invalid");
  }

  @Tag("scenario:config-keys/an-unset-release-feed-names-the-project-releases-and-upgrades-nothing")
  @Test
  void readsTheReleasesOfTheProjectWhenNoUrlIsWritten() {
    GithubReleaseFeed feed =
        new GithubReleaseFeed(
            HttpClient.newHttpClient(),
            HttpClient.newHttpClient(),
            new ReleaseFeedProperties(null, null, null));

    assertThat(feed.host()).isEqualTo("github.com");
  }

  @Test
  void readsTheLatestVersionFromTheRedirectOfLatest() throws Exception {
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/releases/latest",
        exchange -> {
          exchange.getResponseHeaders().add("Location", "/releases/tag/v0.25.0");
          exchange.sendResponseHeaders(302, -1);
          exchange.close();
        });
    server.start();
    try {
      GithubReleaseFeed feed =
          githubReleaseFeed()
              .withUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/releases/")
              .build();

      assertThat(feed.latest()).isEqualTo(new Reading.Read<>("0.25.0"));
    } finally {
      server.stop(0);
    }
  }

  @Test
  void namesNoVersionWhenLatestIsNotFound() throws Exception {
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/releases/latest",
        exchange -> {
          exchange.sendResponseHeaders(404, -1);
          exchange.close();
        });
    server.start();
    try {
      GithubReleaseFeed feed =
          githubReleaseFeed()
              .withUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/releases")
              .build();

      assertThat(feed.latest()).isEqualTo(new Reading.Gone<>());
    } finally {
      server.stop(0);
    }
  }

  @Tag("scenario:principles/a-release-feed-that-errs")
  @Test
  void isUnreadableWhenLatestFailsOnTheServer() throws Exception {
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/releases/latest",
        exchange -> {
          exchange.sendResponseHeaders(503, -1);
          exchange.close();
        });
    server.start();
    try {
      GithubReleaseFeed feed =
          githubReleaseFeed()
              .withUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/releases")
              .build();

      assertThat(feed.latest()).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    } finally {
      server.stop(0);
    }
  }

  @Test
  void writesTheReleaseJarFollowingItsRedirectAndItsChecksumsWhereAsked(@TempDir Path dir)
      throws Exception {
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    HttpHandler toAsset =
        exchange -> {
          exchange.getResponseHeaders().add("Location", "/assets/jagt.jar");
          exchange.sendResponseHeaders(302, -1);
          exchange.close();
        };
    HttpHandler sums =
        exchange -> {
          byte[] body = "sums".getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(200, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        };
    server.createContext(
        "/releases/download/v0.25.0/",
        exchange -> {
          var handler = exchange.getRequestURI().getPath().endsWith(".jar") ? toAsset : sums;
          handler.handle(exchange);
        });
    server.createContext(
        "/assets/",
        exchange -> {
          byte[] body = "jar bytes".getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(200, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        });
    server.start();
    try {
      GithubReleaseFeed feed =
          githubReleaseFeed()
              .withDownloadRedirects(HttpClient.Redirect.NORMAL)
              .withUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/releases")
              .build();

      feed.jar("0.25.0", dir.resolve("a.jar"));
      feed.checksums("0.25.0", dir.resolve("a.sha256"));

      assertThat(dir.resolve("a.jar")).hasContent("jar bytes");
      assertThat(dir.resolve("a.sha256")).hasContent("sums");
    } finally {
      server.stop(0);
    }
  }

  @Test
  void failsWhenTheDownloadAnswersAnHttpError(@TempDir Path dir) throws Exception {
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/releases/download/",
        exchange -> {
          exchange.sendResponseHeaders(404, -1);
          exchange.close();
        });
    server.start();
    try {
      GithubReleaseFeed feed =
          githubReleaseFeed()
              .withUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/releases")
              .build();

      assertThatThrownBy(() -> feed.jar("0.25.0", dir.resolve("a.jar")))
          .isInstanceOf(IOException.class);
    } finally {
      server.stop(0);
    }
  }
}
