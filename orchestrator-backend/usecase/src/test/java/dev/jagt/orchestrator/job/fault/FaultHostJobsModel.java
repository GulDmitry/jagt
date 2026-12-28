package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.host.AutoUpgrade;
import dev.jagt.orchestrator.job.host.JarStamps;
import dev.jagt.orchestrator.job.host.KeepAwakeJob;
import dev.jagt.orchestrator.job.host.ReleaseCheckJob;
import dev.jagt.orchestrator.job.host.ReleaseFeedRead;
import dev.jagt.orchestrator.job.host.ReleaseStaging;
import dev.jagt.orchestrator.job.host.RunningJarWatch;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.release.Releases;
import dev.jagt.orchestrator.testing.FakeCurrentPointer;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeKeepAwake;
import dev.jagt.orchestrator.testing.FakeReleaseFeed;
import dev.jagt.orchestrator.testing.FakeSupervisor;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/** The jobs that look after the machine jagt runs on. */
final class FaultHostJobsModel {

  private final Notifications notifications =
      FaultUnscriptedModel.port(Notifications.class, "notifications");

  private final AutoUpgrade autoUpgrade = FaultUnscriptedModel.port(AutoUpgrade.class, "upgrade");

  List<BackgroundJob> build(ConfigService config, Reach reach) {
    FakeReleaseFeed feed = new FakeReleaseFeed();
    return List.of(
        new KeepAwakeJob(config, new FakeKeepAwake()),
        new ReleaseCheckJob(
            FakeHost.machine(),
            new ReleaseFeedRead(feed, reach),
            new Releases(new FakeCurrentPointer()),
            autoUpgrade,
            new ReleaseStaging(feed)),
        new RunningJarWatch(
            notifications, FakeHost.machine(), new FakeSupervisor(), new JarStamps()));
  }

  void close() {
    Stream.of(notifications, autoUpgrade).forEach(Mockito.framework()::clearInlineMock);
  }
}
