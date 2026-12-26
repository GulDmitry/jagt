package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.StepClocks;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReconcileJob implements TaskJob {

  private final Reconciliations flow;
  private final StepClocks clocks;
  private final ConfigService config;
  private final NewToShip newToShip;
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
    return Watch.defaults().withStops(StopKind.NONE, StopKind.VERIFY_READ);
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    if (task.work().stopped()) {
      effects.held(taskId);
      return JobOutcome.ran();
    }
    Reconciliations.Reconciled reconciled =
        flow.reconcile(
            taskId,
            clocks.budgets(),
            config.load().arbiter().profile(),
            () -> newToShip.holds(task));
    reconciled
        .landed()
        .ifPresent(landed ->
            log.atInfo()
                .setMessage("status landed from facts")
                .addKeyValue("task", taskId)
                .addKeyValue("previous", landed.previous())
                .addKeyValue("status", landed.now())
                .log());
    effects.apply(taskId, reconciled.decision(), task.standing().statusSince());
    effects.stuck(taskId, task, reconciled.stuck());
    effects.overBudget(taskId, task);
    effects.settle(taskId);
    return JobOutcome.ran();
  }
}
