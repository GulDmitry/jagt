package dev.jagt.orchestrator.adapter.release;

import dev.jagt.orchestrator.port.host.ReleaseFeed;
import java.net.http.HttpClient;
import org.junit.jupiter.api.AfterEach;

class GithubReleaseFeedLiveContractTest extends GithubReleaseFeedContractTest {

  private static final HttpClient FOLLOWING =
      HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();

  private final FakeReleasesPage published = FakeReleasesPage.publishing(VERSION, JAR, SUMS);
  private final FakeReleasesPage empty = FakeReleasesPage.empty();
  private final FakeReleasesPage gone = FakeReleasesPage.gone();

  @AfterEach
  void stopsTheReleasePages() {
    published.close();
    empty.close();
  }

  @Override
  ReleaseFeed publishing() {
    return new GithubReleaseFeed(HttpClient.newHttpClient(), FOLLOWING, published.url());
  }

  @Override
  ReleaseFeed publishingNothing() {
    return new GithubReleaseFeed(HttpClient.newHttpClient(), FOLLOWING, empty.url());
  }

  @Override
  ReleaseFeed unreachable() {
    return new GithubReleaseFeed(HttpClient.newHttpClient(), FOLLOWING, gone.url());
  }
}
