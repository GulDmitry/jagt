package dev.jagt.orchestrator.adapter.release;

import dev.jagt.orchestrator.config.declared.ReleaseFeedProperties;
import dev.jagt.orchestrator.port.host.ReleaseFeed;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Reads the releases page the installers read: {@code latest} redirects to the newest tag. */
@Component
@ConditionalOnProperty(
    name = "orchestrator.release-feed.kind",
    havingValue = "github",
    matchIfMissing = true)
@Slf4j
class GithubReleaseFeed implements ReleaseFeed {

  private static final Duration LOOKUP = Duration.ofSeconds(30);
  private static final Duration DOWNLOAD = Duration.ofMinutes(10);
  private static final String RELEASES = "https://github.com/GulDmitry/jagt/releases";
  private static final int FOUND = 200;
  private static final int NOT_FOUND = 404;
  private static final int REDIRECT_CLASS = 3;

  private final String base;
  private final HttpClient lookup;
  private final HttpClient download;

  GithubReleaseFeed(
      HttpClient lookup,
      @Qualifier("redirectingHttpClient") HttpClient download,
      ReleaseFeedProperties feed) {
    this.lookup = lookup;
    this.download = download;
    String url = Objects.requireNonNullElse(feed.url(), RELEASES);
    base = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }

  @Override
  public String driver() {
    return "github";
  }

  @Override
  public String host() {
    return URI.create(base).getHost();
  }

  @Override
  public Reading<String> latest() {
    HttpResponse<Void> answer;
    try {
      answer =
          send(
              lookup,
              HttpRequest.newBuilder(URI.create(base + "/latest")).timeout(LOOKUP).GET().build(),
              HttpResponse.BodyHandlers.discarding());
    } catch (IOException e) {
      log.atWarn()
          .setMessage("release read failed")
          .addKeyValue("url", base)
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "no newer release looked for until the next run")
          .setCause(e)
          .log();
      return new Reading.Unreadable<>(Observation.Cause.UNREACHED);
    }
    if (answer.statusCode() == NOT_FOUND) {
      return new Reading.Gone<>();
    }
    if (answer.statusCode() / 100 != REDIRECT_CLASS) {
      log.atWarn()
          .setMessage("release read failed")
          .addKeyValue("url", base)
          .addKeyValue("status", answer.statusCode())
          .addKeyValue("cause", "latest answered neither a redirect nor not found")
          .addKeyValue("effect", "no newer release looked for until the next run")
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
    return answer
        .headers()
        .firstValue("location")
        .<Reading<String>>map(location -> new Reading.Read<>(versionOf(location)))
        .orElseGet(Reading.Gone::new);
  }

  @Override
  public void jar(String version, Path target) throws IOException {
    fetch(version, "jagt-" + version + ".jar", target);
  }

  @Override
  public void checksums(String version, Path target) throws IOException {
    fetch(version, "jagt-" + version + ".sha256", target);
  }

  private void fetch(String version, String asset, Path target) throws IOException {
    URI uri = URI.create(base + "/download/v" + version + "/" + asset);
    HttpResponse<Path> answer =
        send(
            download,
            HttpRequest.newBuilder(uri).timeout(DOWNLOAD).GET().build(),
            HttpResponse.BodyHandlers.ofFile(target));
    if (answer.statusCode() != FOUND) {
      throw new IOException("HTTP " + answer.statusCode() + " from " + uri);
    }
  }

  private static <T> HttpResponse<T> send(
      HttpClient client, HttpRequest request, HttpResponse.BodyHandler<T> handler)
      throws IOException {
    try {
      return client.send(request, handler);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IOException("interrupted while reading " + request.uri(), interrupted);
    }
  }

  private static String versionOf(String location) {
    String tag = location.substring(location.lastIndexOf('/') + 1);
    return tag.startsWith("v") ? tag.substring(1) : tag;
  }
}
