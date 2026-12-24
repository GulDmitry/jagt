package dev.jagt.orchestrator.adapter.release;

import dev.jagt.orchestrator.port.host.ReleaseFeed;
import dev.jagt.orchestrator.testing.FakeReleaseFeed;

class GithubReleaseFeedFakeContractTest extends GithubReleaseFeedContractTest {

  @Override
  ReleaseFeed publishing() {
    return new FakeReleaseFeed().publishing(VERSION, JAR, SUMS);
  }

  @Override
  ReleaseFeed publishingNothing() {
    return new FakeReleaseFeed();
  }

  @Override
  ReleaseFeed unreachable() {
    return new FakeReleaseFeed().unreachable();
  }
}
