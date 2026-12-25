package dev.jagt.orchestrator.adapter.release;

import dev.jagt.orchestrator.config.declared.ReleaseFeedProperties;
import java.net.http.HttpClient;
import lombok.With;

@With
public record TestGithubReleaseFeedBuilder(HttpClient.Redirect downloadRedirects, String url) {

  public static TestGithubReleaseFeedBuilder githubReleaseFeed() {
    return new TestGithubReleaseFeedBuilder(
        HttpClient.Redirect.NEVER, "https://git.example.invalid/org/app/releases");
  }

  public GithubReleaseFeed build() {
    return new GithubReleaseFeed(
        HttpClient.newHttpClient(),
        HttpClient.newBuilder().followRedirects(downloadRedirects).build(),
        new ReleaseFeedProperties(null, url, null));
  }
}
