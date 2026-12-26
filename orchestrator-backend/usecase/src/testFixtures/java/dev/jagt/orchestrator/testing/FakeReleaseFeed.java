package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.host.ReleaseFeed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** A release feed holding what was published to it; the one published last is the latest. */
public final class FakeReleaseFeed implements ReleaseFeed {

  private final Map<String, Release> published = new LinkedHashMap<>();
  private boolean unreachable;
  private int downloads;

  public FakeReleaseFeed publishing(String version, String jar, String checksums) {
    published.remove(version);
    published.put(version, new Release(jar, checksums));
    return this;
  }

  public FakeReleaseFeed unreachable() {
    unreachable = true;
    return this;
  }

  public int downloads() {
    return downloads;
  }

  @Override
  public String driver() {
    return "fake";
  }

  @Override
  public String host() {
    return "releases.example.invalid";
  }

  @Override
  public Reading<String> latest() {
    if (unreachable) {
      return new Reading.Unreadable<>(Observation.Cause.UNREACHED);
    }
    return published.keySet().stream()
        .reduce((_, last) -> last)
        .<Reading<String>>map(Reading.Read::new)
        .orElseGet(Reading.Gone::new);
  }

  @Override
  public void jar(String version, Path target) throws IOException {
    Release release = held(version);
    downloads++;
    Files.writeString(target, release.jar());
  }

  @Override
  public void checksums(String version, Path target) throws IOException {
    Files.writeString(target, held(version).checksums());
  }

  private Release held(String version) throws IOException {
    reachable();
    Release release = published.get(version);
    if (release == null) {
      throw new IOException("no release " + version + " is published");
    }
    return release;
  }

  private void reachable() throws IOException {
    if (unreachable) {
      throw new IOException("connection refused");
    }
  }

  private record Release(String jar, String checksums) {}
}
