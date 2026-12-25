package dev.jagt.orchestrator.adapter.release;

import static dev.jagt.orchestrator.adapter.release.TestGithubReleaseFeedBuilder.githubReleaseFeed;

import dev.jagt.orchestrator.port.host.ReleaseFeed;
import java.net.http.HttpClient;
import org.junit.jupiter.api.AfterEach;

class GithubReleaseFeedLiveContractTest extends GithubReleaseFeedContractTest {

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
    return githubReleaseFeed()
        .withDownloadRedirects(HttpClient.Redirect.NORMAL)
        .withUrl(published.url())
        .build();
  }

  @Override
  ReleaseFeed publishingNothing() {
    return githubReleaseFeed()
        .withDownloadRedirects(HttpClient.Redirect.NORMAL)
        .withUrl(empty.url())
        .build();
  }

  @Override
  ReleaseFeed unreachable() {
    return githubReleaseFeed()
        .withDownloadRedirects(HttpClient.Redirect.NORMAL)
        .withUrl(gone.url())
        .build();
  }
}
