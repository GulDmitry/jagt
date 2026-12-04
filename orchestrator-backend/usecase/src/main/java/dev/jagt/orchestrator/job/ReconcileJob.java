package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.Reconciler;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.job.reconcile.ReconcileEffects;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.worktree.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReconcileJob implements TaskJob {

  private final FlowReports flow;
  private final OrchestratorProperties properties;
  private final ConfigService config;
  private final WorktreeChanges changes;
  private final ReconcileEffects effects;

  @Override
  public String id() {
    return "reconcile";
  }

  @Override
  public String describe() {
    return "land each task where its stored facts say it stands";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(5);
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public Watch watch() {
    return Watch.defaults();
  }

  @Override
  public void run(String taskId, TaskState task) {
    FlowReports.Reconciled reconciled =
        flow.reconcile(
            taskId,
            Reconciler.Budgets.uniform(properties.watchdog().staleAfter()),
            config.load().arbiter().profile(),
            () -> changes.anythingNewToShip(task));
    reconciled
        .landed()
        .ifPresent(landed ->
            log.atInfo()
                .setMessage("status landed from facts")
                .addKeyValue("task", taskId)
                .addKeyValue("previous", landed.previous())
                .addKeyValue("status", landed.now())
                .log());
    effects.apply(taskId, reconciled.decision());
  }
}
