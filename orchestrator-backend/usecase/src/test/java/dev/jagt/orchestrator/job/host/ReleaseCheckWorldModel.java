package dev.jagt.orchestrator.job.host;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.release.Releases;
import dev.jagt.orchestrator.testing.FakeCurrentPointer;
import dev.jagt.orchestrator.testing.FakeReleaseFeed;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public final class ReleaseCheckWorldModel {

  private final HostMachine host = mock(HostMachine.class);
  private final Reach reach = mock(Reach.class);
  private final Releases releases = new Releases(new FakeCurrentPointer());
  private final AutoUpgrade autoUpgrade = mock(AutoUpgrade.class);

  public Path runningFrom(Path root, String version) throws IOException {
    Path running = Files.createDirectories(root.resolve("versions").resolve(version));
    Files.writeString(running.resolve("jagt.jar"), "running");
    when(host.jar()).thenReturn(Optional.of(running.resolve("jagt.jar")));
    return running;
  }

  public ReleaseCheckJob job(FakeReleaseFeed feed) {
    return new ReleaseCheckJob(
        host, new ReleaseFeedRead(feed, reach), releases, autoUpgrade, new ReleaseStaging(feed));
  }

  public HostMachine host() {
    return host;
  }

  public Reach reach() {
    return reach;
  }

  public Releases releases() {
    return releases;
  }

  public AutoUpgrade autoUpgrade() {
    return autoUpgrade;
  }
}
