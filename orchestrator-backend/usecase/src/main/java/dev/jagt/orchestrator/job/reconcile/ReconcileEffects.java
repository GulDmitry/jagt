package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.service.stop.TaskStops;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Runs a decision through the effect of its step's kind; a kind with none takes no decision. */
@Service
@RequiredArgsConstructor
public class ReconcileEffects {

  private final List<StepEffect> effects;
  private final TaskStops stops;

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
          effectOf(stop.step())
              .ifPresent(effect ->
                  stops.stop(taskId, stop.stop().trigger(), effect.evidence(taskId, stop.stop())));
    }
  }

  public void settle(String taskId) {
    effects.forEach(effect -> effect.settled(taskId));
  }

  private Optional<StepEffect> effectOf(ProgressStep step) {
    return effects.stream().filter(effect -> effect.step().equals(step)).findFirst();
  }
}
