package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.job.master.TestMasterRepoJobBuilder.masterRepoJob;
import static dev.jagt.orchestrator.job.usage.TestUsageLimitsJobBuilder.usageLimitsJob;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.master.MasterRepoJob;
import dev.jagt.orchestrator.job.tracker.IntakeJob;
import dev.jagt.orchestrator.job.tracker.IntakeQueue;
import dev.jagt.orchestrator.job.tracker.IntakeScreen;
import dev.jagt.orchestrator.job.tracker.IntakeStart;
import dev.jagt.orchestrator.job.usage.UsageLimitsJob;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.service.worktree.change.KeptPaths;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/** The jobs that take work from outside the board, over collaborators no schedule scripts. */
final class FaultOperatorJobsModel {

  private final CommandService commands =
      FaultUnscriptedModel.port(CommandService.class, "commands");
  private final KeptPaths kept = FaultUnscriptedModel.port(KeptPaths.class, "kept paths");
  private final TurnMarks marks = FaultUnscriptedModel.port(TurnMarks.class, "turn marks");
  private final IntakeQueue queue = FaultUnscriptedModel.port(IntakeQueue.class, "intake queue");
  private final IntakeStart starts = FaultUnscriptedModel.port(IntakeStart.class, "intake start");
  private final IntakeScreen screen =
      FaultUnscriptedModel.port(IntakeScreen.class, "intake screen");
  private final UsageLimits limits = FaultUnscriptedModel.port(UsageLimits.class, "usage limits");
  private final Notifications notifications =
      FaultUnscriptedModel.port(Notifications.class, "notifications");

  List<BackgroundJob> build(
      Path root, StateService state, ConfigService config, TaskStops stops, Clock clock) {
    MasterRepoJob repo = masterRepoJob().build(state, config, commands, kept, stops, marks);
    UsageLimitsJob usage =
        usageLimitsJob()
            .withAlerts(root.resolve("usage-alerts"))
            .build(limits, notifications, clock);
    return List.of(repo, new IntakeJob(config, queue, starts, screen), usage);
  }

  void close() {
    Stream.of(commands, kept, marks, queue, starts, screen, limits, notifications)
        .forEach(Mockito.framework()::clearInlineMock);
  }
}
