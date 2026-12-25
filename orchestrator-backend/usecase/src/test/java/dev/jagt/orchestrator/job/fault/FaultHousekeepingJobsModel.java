package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.housekeeping.HuskSweep;
import dev.jagt.orchestrator.job.housekeeping.ProjectCloner;
import dev.jagt.orchestrator.job.housekeeping.ProjectClonesJob;
import dev.jagt.orchestrator.job.housekeeping.WorktreeOrphanScanner;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.OrphanScan;
import dev.jagt.orchestrator.testing.FakeCommands;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/** The jobs that tidy the clones and worktrees, over collaborators no schedule scripts. */
final class FaultHousekeepingJobsModel {

  private final OrphanScan orphanScan = FaultUnscriptedModel.port(OrphanScan.class, "orphan scan");
  private final Notifications notifications =
      FaultUnscriptedModel.port(Notifications.class, "notifications");

  List<BackgroundJob> build(ConfigService config, Reach reach) {
    return List.of(
        new WorktreeOrphanScanner(orphanScan, new HuskSweep(), notifications),
        new ProjectClonesJob(
            config,
            new ProjectCloner(new FakeCommands(), new FakeJobFaults()),
            reach,
            new FakeJobFaults()));
  }

  void close() {
    Stream.of(orphanScan, notifications).forEach(Mockito.framework()::clearInlineMock);
  }
}
