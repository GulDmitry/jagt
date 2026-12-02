package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.capability.Watch;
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
  private final WorktreeChanges changes;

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
    flow.tick(taskId, properties.watchdog().staleAfter(), () -> changes.anythingNewToShip(task))
        .ifPresent(landed ->
            log.atInfo()
                .setMessage("status landed from facts")
                .addKeyValue("task", taskId)
                .addKeyValue("previous", landed.previous())
                .addKeyValue("status", landed.now())
                .log());
  }
}
