package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.Stuck;
import dev.jagt.orchestrator.job.StuckLog;
import dev.jagt.orchestrator.job.reconcile.exhausted.ExhaustedRows;
import dev.jagt.orchestrator.job.reconcile.usage.UsageEffect;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Runs a decision through the effect of its step's kind; a kind with none takes no decision. A stop
 * the step's own policy earned is told once, and forgotten when the stop ends. A silence stop on a
 * turn that failed on the usage limit ends once the limit has reset.
 */
@Service
@RequiredArgsConstructor
public class ReconcileEffects {

  private final List<StepEffect> effects;
  private final TaskStops stops;
  private final ExhaustedRows exhausted;
  private final UsageEffect usage;
  private final StuckLog stuckLog;

  public void apply(String taskId, Decision decision, long statusSince) {
    switch (decision) {
      case null -> throw new IllegalArgumentException("decision");
      case Decision.Stay stay -> {}
      case Decision.Land land ->
          effectOf(land.step()).ifPresent(effect -> effect.handBack(taskId, statusSince));
      case Decision.Rerun rerun -> effectOf(rerun.step()).ifPresent(effect -> effect.rerun(taskId));
      case Decision.Repeat repeat ->
          effectOf(repeat.step()).ifPresent(effect -> effect.repeated(taskId));
      case Decision.Retry retry -> effectOf(retry.step()).ifPresent(effect -> effect.retry(taskId));
      case Decision.Restart restart ->
          effectOf(restart.step()).ifPresent(effect -> effect.restart(taskId));
      case Decision.Stop stop ->
          effectOf(stop.step()).ifPresent(effect -> stopped(taskId, stop, effect));
    }
  }

  public void stuck(String taskId, TaskState task, Optional<Stuck> stuck) {
    stuck.ifPresent(found -> stuckLog.recordOnce(taskId, task, found));
  }

  public void overBudget(String taskId, TaskState task) {
    usage.overBudget(taskId, task);
  }

  public void held(String taskId) {
    effects.forEach(effect -> effect.held(taskId));
  }

  public void settle(String taskId) {
    effects.forEach(effect -> effect.settled(taskId));
    exhausted.cleared(taskId);
    usage.endIfReset(taskId);
  }

  private void stopped(String taskId, Decision.Stop decision, StepEffect effect) {
    TaskStop earned = usage.named(taskId, decision.stop());
    stops
        .stop(taskId, earned.trigger(), effect.evidence(taskId, earned))
        .filter(standing -> standing.trigger() == earned.trigger() && !decision.owed())
        .ifPresent(standing -> exhausted.told(taskId, decision.step(), standing));
  }

  private Optional<StepEffect> effectOf(ProgressStep step) {
    return effects.stream().filter(effect -> effect.step().equals(step)).findFirst();
  }
}
