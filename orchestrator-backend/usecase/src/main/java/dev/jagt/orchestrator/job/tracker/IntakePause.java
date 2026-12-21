package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Intake waits while as many open tasks as {@code tracker.intake.maxYours} are the human's move.
 * The wait is told once per pause, through the history.
 */
@Component
@RequiredArgsConstructor
public class IntakePause {

  private final StateService stateService;
  private final NextMove next;
  private final IntakeHistory history;

  public boolean holds(TrackerConfig tracker) {
    Integer max = tracker.maxYours();
    if (max == null) {
      history.pauseOff();
      return false;
    }
    long yours = yours();
    if (yours < max) {
      history.pauseOff();
      return false;
    }
    history.pauseOn(yours, max);
    return true;
  }

  private long yours() {
    return stateService.tasks().values().stream()
        .filter(task -> next.of(task).owner() == Owner.YOU)
        .count();
  }
}
